package dev.oba.prof;

import dev.oba.loader.Loader;
import dev.oba.loader.TickMeter;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 卡顿归因：靠采样回答「刚才那一下是谁卡的」。
 *
 * <p>做法借了几样现成东西的思路，但都没有把它们搬进来：</p>
 * <ul>
 *   <li><b>spark</b>：同样是「只盯服务器线程、按毫秒级间隔采样、把样本按模组聚合」，也同样是
 *       「平时不吭声，超过阈值才出一条结论」。区别是 spark 带 async-profiler 的本地库，能出火焰图；
 *       这里只出「模组 + 调用链」的文字版。</li>
 *   <li><b>async-profiler</b>：用它区分 cpu 与 wall 模式的做法——cpu 只数 {@code RUNNABLE} 的样本，
 *       wall 把等待锁/等待 IO 也算进来。这里两种都支持，见 {@code -Doba.lag.mode}。它的
 *       {@code AsyncGetCallTrace} 能绕开安全点偏差，纯 Java 拿不到，所以这里加了采样抖动：
 *       固定 10 毫秒会和服务器 50 毫秒的 tick 节奏共振，看起来「每次都在同一个地方」。</li>
 *   <li><b>JFR</b>：{@code jdk.ExecutionSample} 才是「带 GC/锁原因」的采样。可选开一份常驻记录，
 *       卡顿超过 500 毫秒时把最近两分钟落盘，交给 JMC 看，见 {@link JfrTap}。</li>
 *   <li><b>Observable</b>：观察者模式——采样器自己不做 IO、不打印，只在「一段卡顿结束」
 *       和「分配尖峰出现」时通知订阅者。窗口、CLI、以后的自动化都从同一处拿结论。</li>
 * </ul>
 *
 * <p>开销：每 10 毫秒一次 {@code getState()} +（必要时）{@code getStackTrace()}，单线程，
 * 不碰阻塞队列，不加锁（统计用 {@code ConcurrentHashMap}）。</p>
 */
public final class LagProfiler implements TickMeter {

    /** 一段卡顿。{@code waited} 表示里面包含「等待锁/等待唤醒」的样本，不是纯 CPU 忙。 */
    public record Stall(long startMillis, long durationMillis, long samples,
                        List<Map.Entry<String, Long>> mods,
                        List<Map.Entry<String, Long>> paths,
                        boolean waited) {
    }

    /** 分配尖峰：{@code bytesPerSecond} 是估算值，{@code modId} 是当时栈顶的模组（可能为空）。 */
    public record Alloc(long atMillis, long bytesPerSecond, String modId) {
    }

    /**
     * 一次 tick 的耗时。
     *
     * <p>{@code estimated} 为真表示这次没拿到「tick 开始」事件（26.x Forge 的适配层就没有），
     * 耗时是按两次 tick 的间隔减 50 毫秒估的，只能看趋势不能当精确值。</p>
     */
    public record Tick(long startMillis, long durationMillis, boolean estimated,
                       List<Map.Entry<String, Long>> mods) {
    }

    /** 一条采样：时间点、归属到的模组、模组调用链。 */
    private record Sample(long millis, String modId, String path) {
    }

    /** 观察者。回调在采样线程上执行，实现要快，不要在里面做 IO。 */
    public interface Observer {
        default void onStall(Stall stall) {
        }

        default void onAllocation(Alloc alloc) {
        }
    }

    private static final long DEFAULT_STALL_MILLIS = 100L;
    private static final long BIG_STALL_MILLIS = 500L;
    private static final long DEFAULT_ALLOC_BYTES = 8L * 1024L * 1024L;
    private static final int HISTORY = 20;

    private final ModIndex index = new ModIndex();
    private final Map<String, Long> totalByMod = new ConcurrentHashMap<>();
    // 分配尖峰按模组累计：只报总速率定不了责，这一项回答「谁在抛对象」
    private final Map<String, Long> allocByMod = new ConcurrentHashMap<>();
    private final Map<String, Long> pathCount = new ConcurrentHashMap<>();
    private final ArrayDeque<Stall> history = new ArrayDeque<>();
    private final List<Observer> observers = new CopyOnWriteArrayList<>();
    private final AtomicLong samples = new AtomicLong();
    private final AtomicLong stalls = new AtomicLong();
    private final AtomicLong worstMillis = new AtomicLong();

    private volatile boolean running;
    private volatile Thread sampler;
    private volatile Thread target;
    private volatile long targetId = -1L;
    private volatile long targetCheckedAt;
    private volatile String lastStreak = "";
    private volatile String lastAllocText = "";
    private volatile Alloc lastAlloc;
    private volatile boolean jfrOn;

    // ── tick 耗时 ────────────────────────────────────────────────────────────
    // 和采样器分开记：tick 是"每次都给一个数"，采样只在服务器线程忙的时候才有样本
    private static final int TICK_HISTORY = 600;
    private static final int SLOW_TICK_HISTORY = 20;
    private static final int SAMPLE_RING = 3000;
    private static final int FLAME_DEPTH = 8;

    private final ArrayDeque<Long> tickMillis = new ArrayDeque<>();
    private final ArrayDeque<Tick> slowTicks = new ArrayDeque<>();
    private final ArrayDeque<Sample> ring = new ArrayDeque<>();
    private final Map<String, Long> collapsed = new ConcurrentHashMap<>();
    private final AtomicLong ticks = new AtomicLong();
    private final AtomicLong slowTickCount = new AtomicLong();
    private final AtomicLong maxTickMillis = new AtomicLong();
    private volatile long tickStartNanos;
    private volatile long lastTickEndNanos;
    private volatile long lastTickMillis;
    private volatile boolean lastTickEstimated;

    // ── 配置 ────────────────────────────────────────────────────────────────

    public int intervalMillis() {
        int v = dev.oba.config.ObaConfig.get().propertyThenInt("oba.lag.interval", "lag.interval", 10);
        return Math.max(1, Math.min(100, v));
    }

    /** {@code cpu}（默认）/ {@code wall} / {@code both}。配置文件优先，-Doba.lag.mode 可临时覆盖。 */
    public String mode() {
        String v = dev.oba.config.ObaConfig.get()
                .propertyThenFile("oba.lag.mode", "lag.mode", "cpu").toLowerCase(Locale.ROOT);
        return switch (v) {
            case "wall", "both" -> v;
            default -> "cpu";
        };
    }

    private long stallMillis() {
        return Math.max(20L, dev.oba.config.ObaConfig.get()
                .propertyThenInt("oba.lag.stall", "lag.stall", (int) DEFAULT_STALL_MILLIS));
    }

    private long allocBytes() {
        long mb = dev.oba.config.ObaConfig.get()
                .propertyThenInt("oba.lag.allocMB", "lag.allocMB", (int) (DEFAULT_ALLOC_BYTES / 1024L / 1024L));
        return Math.max(1L, mb) * 1024L * 1024L;
    }

    private static int intProperty(String key, int fallback) {
        try {
            return Integer.parseInt(System.getProperty(key, String.valueOf(fallback)).trim());
        } catch (Throwable t) {
            return fallback;
        }
    }

    // ── 生命周期 ────────────────────────────────────────────────────────────

    public synchronized void start() {
        if (running) {
            return;
        }
        index.rebuild();
        running = true;
        if (JfrTap.wanted()) {
            jfrOn = JfrTap.start(dumpDir());
        }
        Thread t = new Thread(this::loop, "oba-lag");
        t.setDaemon(true);
        sampler = t;
        t.start();
    }

    public synchronized void stop() {
        running = false;
        Thread t = sampler;
        if (t != null) {
            t.interrupt();
        }
        JfrTap.stop();
        jfrOn = false;
    }

    public boolean running() {
        return running;
    }

    public boolean jfrRunning() {
        return jfrOn && JfrTap.running();
    }

    /** 手动落一份 JFR 记录；没开或失败返回 null。 */
    public Path dumpJfr() {
        return JfrTap.running() ? JfrTap.dump("manual") : null;
    }

    public void observe(Observer o) {
        if (o != null) {
            observers.add(o);
        }
    }

    public void forget(Observer o) {
        observers.remove(o);
    }

    public void reset() {
        totalByMod.clear();
        pathCount.clear();
        samples.set(0);
        stalls.set(0);
        worstMillis.set(0);
        lastStreak = "";
        lastAllocText = "";
        lastAlloc = null;
        synchronized (history) {
            history.clear();
        }
        ticks.set(0);
        slowTickCount.set(0);
        maxTickMillis.set(0);
        lastTickMillis = 0L;
        lastTickEstimated = false;
        synchronized (tickMillis) {
            tickMillis.clear();
            slowTicks.clear();
        }
        synchronized (ring) {
            ring.clear();
        }
        collapsed.clear();
    }

    // ── tick 耗时 ────────────────────────────────────────────────────────────

    /** 慢 tick 的门槛，可用 {@code -Doba.lag.tick} 调；原版目标是 50 毫秒。 */
    public long slowTickMillis() {
        return Math.max(1L, dev.oba.config.ObaConfig.get().propertyThenInt("oba.lag.tick", "lag.tick", 55));
    }

    @Override
    public void tickStart() {
        tickStartNanos = System.nanoTime();
    }

    @Override
    public void tickEnd() {
        long now = System.nanoTime();
        long start = tickStartNanos;
        long endWall = System.currentTimeMillis();
        long duration;
        boolean estimated;
        if (start > 0L && now > start) {
            duration = Math.max(0L, (now - start) / 1_000_000L);
            estimated = false;
            tickStartNanos = 0L;
        } else {
            // 没拿到开始事件（或开始事件没挂上）：用间隔减去 50 毫秒的目标 tick 长度估算
            long prev = lastTickEndNanos;
            long gap = prev > 0L ? (now - prev) / 1_000_000L : 0L;
            duration = Math.max(0L, gap - 50L);
            estimated = true;
        }
        lastTickEndNanos = now;
        lastTickMillis = duration;
        lastTickEstimated = estimated;
        ticks.incrementAndGet();
        maxTickMillis.accumulateAndGet(duration, Math::max);
        synchronized (tickMillis) {
            tickMillis.addLast(duration);
            while (tickMillis.size() > TICK_HISTORY) {
                tickMillis.removeFirst();
            }
        }
        if (duration >= slowTickMillis()) {
            slowTickCount.incrementAndGet();
            Tick tick = new Tick(endWall - duration, duration, estimated,
                    attributeWindow(endWall - duration, endWall, 3));
            synchronized (tickMillis) {
                slowTicks.addFirst(tick);
                while (slowTicks.size() > SLOW_TICK_HISTORY) {
                    slowTicks.removeLast();
                }
            }
        }
    }

    public long tickCount() {
        return ticks.get();
    }

    public long slowTickCountValue() {
        return slowTickCount.get();
    }

    public long lastTickMillis() {
        return lastTickMillis;
    }

    public boolean lastTickEstimated() {
        return lastTickEstimated;
    }

    public long maxTickMillisValue() {
        return maxTickMillis.get();
    }

    /** 分位数（p50 / p95 / p99 / 最长），没有数据时全 0。 */
    public long[] tickPercentiles() {
        List<Long> copy;
        synchronized (tickMillis) {
            copy = new ArrayList<>(tickMillis);
        }
        if (copy.isEmpty()) {
            return new long[]{0L, 0L, 0L, 0L};
        }
        copy.sort(Comparator.naturalOrder());
        long max = copy.get(copy.size() - 1);
        return new long[]{
                quantile(copy, 0.50),
                quantile(copy, 0.95),
                quantile(copy, 0.99),
                max
        };
    }

    private static long quantile(List<Long> sorted, double q) {
        int idx = (int) Math.round(q * (sorted.size() - 1));
        idx = Math.max(0, Math.min(sorted.size() - 1, idx));
        return sorted.get(idx);
    }

    public List<Tick> slowTicks(int limit) {
        synchronized (tickMillis) {
            int n = Math.max(1, Math.min(limit, slowTicks.size()));
            return new ArrayList<>(slowTicks).subList(0, n);
        }
    }

    /** tick 一行摘要，给窗口顶栏和 CLI 用。 */
    public String tickSummary(boolean chinese) {
        long[] p = tickPercentiles();
        String tpl = chinese
                ? "tick %d 次 · p50 %d ms · p95 %d ms · p99 %d ms · 最长 %d ms · 慢 tick %d 次（>%d ms）%s"
                : "%d ticks · p50 %d ms · p95 %d ms · p99 %d ms · max %d ms · %d slow (>%d ms)%s";
        String tail = lastTickEstimated ? (chinese ? " · 最近一次为估算" : " · last one estimated") : "";
        return String.format(Locale.ROOT, tpl, ticks.get(), p[0], p[1], p[2], p[3],
                slowTickCount.get(), slowTickMillis(), tail);
    }

    /**
     * 把一段时间窗里采样到的模组投票汇总出来，用来回答「这一下 tick 慢，是哪些模组在里面」。
     */
    public List<Map.Entry<String, Long>> attributeWindow(long fromMillis, long toMillis, int limit) {
        Map<String, Long> votes = new HashMap<>();
        long from = Math.min(fromMillis, toMillis);
        long to = Math.max(fromMillis, toMillis);
        synchronized (ring) {
            for (Sample s : ring) {
                if (s.millis() < from || s.millis() > to) {
                    continue;
                }
                if (!s.modId().isEmpty()) {
                    votes.merge(s.modId(), 1L, Long::sum);
                }
            }
        }
        return top(votes, Math.max(1, limit));
    }

    /** 折叠栈（火焰图数据）：{@code "modA;modB;modC" -> 样本数}。 */
    /** 分配速率按模组累计（字节/秒），从大到小由调用方排。 */
    public Map<String, Long> allocationByMod() {
        return allocByMod;
    }

    public Map<String, Long> collapsed() {
        return new HashMap<>(collapsed);
    }

    // ── 采样循环 ────────────────────────────────────────────────────────────

    private void loop() {
        long busySince = 0L;
        long busySamples = 0L;
        boolean busyWaited = false;
        Map<String, Long> streakMods = new HashMap<>();
        Map<String, Long> streakPaths = new HashMap<>();
        long allocCheckedAt = System.currentTimeMillis();
        long allocLast = -1L;

        while (running) {
            int base = intervalMillis();
            // 抖动：避开与 tick 周期共振，也让长时间采样看起来不像「每 10 毫秒准时一次」
            long nap = base + ThreadLocalRandom.current().nextInt(Math.max(1, base / 2));
            try {
                Thread.sleep(nap);
            } catch (InterruptedException e) {
                break;
            }
            Thread t = targetThread();
            if (t == null) {
                continue;
            }
            Thread.State state = stateOf(t);
            if (state == null || state == Thread.State.TERMINATED) {
                continue;
            }
            boolean runnable = state == Thread.State.RUNNABLE;

            ModIndex.ModFrame frame = null;
            String path = "";
            String deep = "";
            if (runnable || "wall".equals(mode()) || "both".equals(mode())) {
                StackTraceElement[] stack = stackOf(t);
                frame = index.firstModFrame(stack);
                path = index.modPath(stack, 3);
                if (frame != null) {
                    deep = index.modPath(stack, FLAME_DEPTH);
                }
            }

            boolean waiting = !runnable && frame != null && isWait(state);
            boolean busy = runnable || waiting;
            if ((runnable || ("wall".equals(mode()) && waiting))) {
                samples.incrementAndGet();
                if (frame != null) {
                    totalByMod.merge(frame.modId(), 1L, Long::sum);
                    if (!path.isEmpty()) {
                        pathCount.merge(path, 1L, Long::sum);
                    }
                    if (!deep.isEmpty()) {
                        collapsed.merge(deep, 1L, Long::sum);
                    }
                    synchronized (ring) {
                        ring.addLast(new Sample(System.currentTimeMillis(), frame.modId(), deep));
                        while (ring.size() > SAMPLE_RING) {
                            ring.removeFirst();
                        }
                    }
                }
            }

            long now = System.currentTimeMillis();
            if (busy) {
                if (busySince == 0L) {
                    busySince = now;
                    busySamples = 0L;
                    busyWaited = false;
                }
                busySamples++;
                if (waiting) {
                    busyWaited = true;
                }
                if (frame != null) {
                    streakMods.merge(frame.modId(), 1L, Long::sum);
                    if (!path.isEmpty()) {
                        streakPaths.merge(path, 1L, Long::sum);
                    }
                }
            } else if (busySince != 0L) {
                finishStall(busySince, now, busySamples, streakMods, streakPaths, busyWaited);
                busySince = 0L;
                streakMods = new HashMap<>();
                streakPaths = new HashMap<>();
            }

            if (now - allocCheckedAt >= 1000L) {
                allocCheckedAt = now;
                long allocated = allocatedBytes();
                if (allocLast >= 0L && allocated > allocLast) {
                    long rate = allocated - allocLast;
                    if (rate >= allocBytes()) {
                        Alloc a = new Alloc(now, rate, frame == null ? "" : frame.modId());
                        if (!a.modId().isEmpty()) {
                            allocByMod.merge(a.modId(), rate, Long::sum);
                        }
                        lastAlloc = a;
                        lastAllocText = formatRate(rate) + (a.modId().isEmpty() ? "" : " · " + a.modId());
                        for (Observer o : observers) {
                            try {
                                o.onAllocation(a);
                            } catch (Throwable ignored) {
                                // 观察者出错不能连累采样线程
                            }
                        }
                    }
                }
                allocLast = allocated;
            }
        }
    }

    private void finishStall(long since, long now, long busySamples, Map<String, Long> mods,
                             Map<String, Long> paths, boolean waited) {
        long duration = now - since;
        if (duration < stallMillis() || mods.isEmpty()) {
            return;
        }
        Stall stall = new Stall(since, duration, busySamples, top(mods, 3), top(paths, 3), waited);
        stalls.incrementAndGet();
        worstMillis.accumulateAndGet(duration, Math::max);
        lastStreak = describe(stall);
        synchronized (history) {
            history.addFirst(stall);
            while (history.size() > HISTORY) {
                history.removeLast();
            }
        }
        for (Observer o : observers) {
            try {
                o.onStall(stall);
            } catch (Throwable ignored) {
                // 同上
            }
        }
        if (jfrOn && duration >= BIG_STALL_MILLIS) {
            JfrTap.dump("stall-" + duration + "ms");
        }
    }

    private static String describe(Stall stall) {
        StringBuilder sb = new StringBuilder();
        sb.append(stall.durationMillis()).append(" ms");
        if (stall.waited()) {
            sb.append("（含等待）");
        }
        sb.append(" · ");
        long total = 0L;
        for (Map.Entry<String, Long> e : stall.mods()) {
            total += e.getValue();
        }
        int i = 0;
        for (Map.Entry<String, Long> e : stall.mods()) {
            if (i++ > 0) {
                sb.append(" / ");
            }
            sb.append(e.getKey()).append(' ').append(pct(e.getValue(), total)).append('%');
        }
        return sb.toString();
    }

    private static long pct(long part, long total) {
        return total <= 0L ? 0L : Math.round(part * 100.0 / total);
    }

    // ── 线程与栈 ────────────────────────────────────────────────────────────

    private Thread targetThread() {
        Thread cached = target;
        if (cached != null && cached.isAlive()) {
            return cached;
        }
        long now = System.currentTimeMillis();
        if (now - targetCheckedAt < 1000L) {
            return cached != null && cached.isAlive() ? cached : null;
        }
        targetCheckedAt = now;
        Thread best = null;
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            String name = t.getName();
            if ("Server thread".equals(name)) {
                best = t;
                break;
            }
            if (best == null && "Render thread".equals(name)) {
                best = t;
            }
        }
        target = best;
        targetId = best == null ? -1L : best.getId();
        return best;
    }

    private static Thread.State stateOf(Thread t) {
        try {
            ThreadMXBean mx = ManagementFactory.getThreadMXBean();
            ThreadInfo info = mx.getThreadInfo(t.getId());
            if (info != null) {
                return info.getThreadState();
            }
        } catch (Throwable ignored) {
            // 拿不到就走下面
        }
        try {
            return t.getState();
        } catch (Throwable t2) {
            return null;
        }
    }

    private static StackTraceElement[] stackOf(Thread t) {
        try {
            return t.getStackTrace();
        } catch (Throwable t2) {
            return new StackTraceElement[0];
        }
    }

    private static boolean isWait(Thread.State state) {
        return state == Thread.State.BLOCKED
                || state == Thread.State.WAITING
                || state == Thread.State.TIMED_WAITING;
    }

    private long allocatedBytes() {
        long id = targetId;
        if (id < 0L) {
            return -1L;
        }
        try {
            ThreadMXBean mx = ManagementFactory.getThreadMXBean();
            if (mx instanceof com.sun.management.ThreadMXBean sun) {
                return sun.getThreadAllocatedBytes(id);
            }
        } catch (Throwable ignored) {
            // 非 HotSpot 实现没有这个指标
        }
        return -1L;
    }

    private Path dumpDir() {
        try {
            Path dir = Loader.env().gameDir();
            if (dir != null) {
                return dir.resolve("OBADump");
            }
        } catch (Throwable ignored) {
            // 加载器还没绑定时没有游戏目录
        }
        return Path.of("OBADump").toAbsolutePath();
    }

    // ── 对外读数 ────────────────────────────────────────────────────────────

    public long samples() {
        return samples.get();
    }

    public long stallCount() {
        return stalls.get();
    }

    public long worstStallMillis() {
        return worstMillis.get();
    }

    public String lastStreak() {
        return lastStreak;
    }

    public String allocationBy() {
        return lastAllocText;
    }

    public Alloc lastAllocation() {
        return lastAlloc;
    }

    public List<Stall> recent(int limit) {
        synchronized (history) {
            int n = Math.max(1, Math.min(limit, history.size()));
            return new ArrayList<>(history).subList(0, n);
        }
    }

    public List<Map.Entry<String, Long>> totals() {
        return top(totalByMod, 5);
    }

    public List<Map.Entry<String, Long>> topPaths(int limit) {
        return top(pathCount, Math.max(1, limit));
    }

    public String coverage(boolean chinese) {
        String tpl = chinese ? "归属：直接认出 %d 次、按名字猜 %d 次、没认出 %d 次（%d 个模组 / %d 个 jar）"
                : "Attribution: %d exact, %d guessed, %d unresolved (%d mods, %d jars)";
        return String.format(Locale.ROOT, tpl, index.exact(), index.guessed(), index.missing(),
                index.mods(), index.jars());
    }

    public String status(boolean chinese) {
        Thread t = target;
        String threadName = t == null ? (chinese ? "未找到" : "not found") : t.getName();
        String modeText = switch (mode()) {
            case "wall" -> chinese ? "wall（含等待）" : "wall (incl. waits)";
            case "both" -> chinese ? "cpu + wall" : "cpu + wall";
            default -> chinese ? "cpu" : "cpu";
        };
        String tpl = chinese
                ? "%s · %d ms · %s · 线程 %s · 采样 %d 次 · 卡顿 %d 段 · 最长 %d ms · JFR %s"
                : "%s · %d ms · %s · thread %s · %d samples · %d stalls · worst %d ms · JFR %s";
        String jfr = JfrTap.running() ? (chinese ? "开" : "on") : (chinese ? "关" : "off");
        return String.format(Locale.ROOT, tpl, running ? (chinese ? "采样中" : "sampling") : (chinese ? "已停" : "stopped"),
                intervalMillis(), modeText, threadName, samples(), stalls.get(), worstMillis.get(), jfr);
    }

    public String pathLine(int limit, boolean chinese) {
        List<Map.Entry<String, Long>> paths = topPaths(limit);
        if (paths.isEmpty()) {
            return "";
        }
        long total = 0L;
        for (Map.Entry<String, Long> e : pathCount.entrySet()) {
            total += e.getValue();
        }
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map.Entry<String, Long> e : paths) {
            if (i++ > 0) {
                sb.append(chinese ? "；" : "; ");
            }
            sb.append(e.getKey()).append(' ').append(pct(e.getValue(), total)).append('%');
        }
        return sb.toString();
    }

    /** 给界面用的速率写法。 */
    public static String rate(long bytesPerSecond) {
        return formatRate(bytesPerSecond);
    }

    private static String formatRate(long bytesPerSecond) {
        if (bytesPerSecond >= 1024L * 1024L) {
            return String.format(Locale.ROOT, "%.1f MB/s", bytesPerSecond / 1024.0 / 1024.0);
        }
        return String.format(Locale.ROOT, "%.0f KB/s", bytesPerSecond / 1024.0);
    }

    private static List<Map.Entry<String, Long>> top(Map<String, Long> map, int limit) {
        List<Map.Entry<String, Long>> list = new ArrayList<>(map.entrySet());
        list.sort(Comparator.<Map.Entry<String, Long>>comparingLong(Map.Entry::getValue).reversed());
        Map<String, Long> sorted = new LinkedHashMap<>();
        for (Map.Entry<String, Long> e : list) {
            if (sorted.size() >= limit) {
                break;
            }
            sorted.put(e.getKey(), e.getValue());
        }
        return new ArrayList<>(sorted.entrySet());
    }
}
