// 游戏内那一半：维护类索引和日志窗口，出错时分析并给出结论。
package dev.oba.mod;

import dev.oba.core.Analyzer;
import dev.oba.core.ClassIndex;
import dev.oba.core.Diagnosis;
import dev.oba.core.LineWindow;
import dev.oba.core.LogAnalyzer;
import dev.oba.core.LogWatcher;
import dev.oba.core.Lang;
import dev.oba.core.Oba;
import dev.oba.core.ModSource;
import dev.oba.core.ProcessProbe;
import dev.oba.core.Reports;
import dev.oba.core.StackTraceParser;
import dev.oba.loader.LoadedMod;
import dev.oba.loader.Loader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public final class Diagnostics {

    private static final int LOG_WINDOW = 400;
    // 要紧的行（错误、致命、异常栈帧）单独留的额度。普通 INFO 再怎么刷也挤不掉它们
    private static final int IMPORTANT_WINDOW = 2000;
    private static final long DEBOUNCE_MILLIS = 2500L;

    private static Diagnostics instance;

    private final LineWindow window = new LineWindow(LOG_WINDOW, IMPORTANT_WINDOW);
    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "Oba-analyser");
                t.setDaemon(true);
                // 启动期给分析线程提两级：别的模组还在构造函数里打日志，
                // 采集到的错误要尽快跟上分析，不能排在普通后台线程后面等 CPU
                t.setPriority(Math.min(Thread.MAX_PRIORITY, Thread.NORM_PRIORITY + 2));
                return t;
            });
    // 排队中的那次分析：去抖排的可以立刻被 FATAL 顶掉，换成「马上分析」
    private final Object schedLock = new Object();
    private volatile ScheduledFuture<?> pendingAnalysis;
    private final AtomicInteger capturedErrors = new AtomicInteger();
    private final AtomicInteger capturedFatals = new AtomicInteger();
    private final List<String> recentVerdicts = new ArrayList<>();

    private volatile Path gameDir;
    private volatile List<ModSource> sources = List.of();
    private volatile ClassIndex index = ClassIndex.empty();
    private volatile Map<String, ModSource> byModId = Map.of();
    private volatile Diagnosis.Report lastReport;
    // 点出元凶时的错误累计数，-1 表示还没点出过元凶
    private final java.util.concurrent.atomic.AtomicInteger errorsAtVerdict =
            new java.util.concurrent.atomic.AtomicInteger(-1);
    // 点出过元凶的那一份分析结果。退出时优先写它：
    // 帧滚出日志窗口之后，最后几次分析往往什么都找不到，
    // 拿那份空结论去覆盖有用的那一份是本末倒置
    private volatile Diagnosis.Report culpritReport;
    private volatile String lastCrashSummary = "";
    private volatile boolean indexing;
    // 建索引时 mods 目录的指纹，下次启动对一下就知道要不要重扫
    private volatile String indexStamp = "";
    private volatile Consumer<String> output = s -> { };

    private final List<LogWatcher> watchers = new ArrayList<>();
    private final CrashReporter reporter = new CrashReporter(this);
    // 致命错误是否立刻分析。索引建好之前不乱分析，出来的报告没有归属信息
    private volatile boolean armed;
    // 索引建好之前就撞上了致命错误，先记着，等索引好了补一次分析
    private volatile boolean verdictPending;
    private final java.util.concurrent.atomic.AtomicBoolean analysisRunning =
            new java.util.concurrent.atomic.AtomicBoolean();

    // 同一行错误连刷的抑制。实机 1.20.1 在启动阶段每帧都会打印一条
    // "shader sampler missing"，一秒三十条，原来的实现每一条都触发一次分析、
    // 每条分析都往日志播一次结论，日志被自己刷爆。这里按"去掉时间戳之后的正文"
    // 做 5 秒窗口去重：重复的行只累计次数，不再排分析
    private static final long REPEAT_WINDOW_MILLIS = 5000L;
    private final Object repeatLock = new Object();
    private String lastErrorExcerpt = "";
    private long lastErrorMillis;
    private int suppressedErrorLines;

    // 一模一样的结论五分钟内只播一次，中间的重复次数攒起来一起报。
    // 实机 1.20.1 启动阶段那个 shader 报错是每帧一条，两秒的窗口挡不住，
    // 按五分钟算，一次会话里同一条结论最多播一次。
    // 记的不止一条：服务端实测过同一份配置错误交替抛两种 ClassCastException，
    // 只记最后一条的话两个键轮流覆盖，"抑制"就完全失效了
    private static final long ANNOUNCE_WINDOW_MILLIS = 300000L;
    private static final int ANNOUNCE_KEYS = 16;
    private final Object announceLock = new Object();
    private final Map<String, Long> announcedAt = new LinkedHashMap<>();
    private final Map<String, Integer> suppressedByKey = new LinkedHashMap<>();
    // 去掉 [时间] [线程/级别] 这类前缀，只留正文，重复行才能对上
    private static final java.util.regex.Pattern LOG_PREFIX_PATTERN = java.util.regex.Pattern.compile(
            "^\\[[^\\]]*\\]\\s*\\[[^\\]]*\\]\\s*(\\[[^\\]]*\\]\\s*)?");

    private Diagnostics() {
        // 预热：日志线程第一次走到去重 / 排队分支时，SeenLine 和两个 lambda 还没加载过。
        // 加载类在 NeoForge 里要走 mixin 变换器（MixinTransformer 的监视器），而那一刻
        // 别的模组加载线程可能正拿着变换器的锁在打日志：log4j 回调本类的 appender，
        // 要拿 seenLock；本线程拿着 seenLock 又要加载类 → 互相等，modloading 卡死。
        // 26.2 实机的 thread dump 就是这样：一边 BLOCKED on seenLock，一边 BLOCKED on MixinTransformer。
        // 在装 appender 之前先把这些类加载掉，日志路径上就不再触发类加载
        seenLines.addLast(new SeenLine("", "", 0L));
        seenLines.pollFirst();
        scheduleAnalysis();
        scheduleImmediateAnalysis();
        if (pendingAnalysis != null) {
            pendingAnalysis.cancel(false);
        }
    }

    public static synchronized Diagnostics get() {
        if (instance == null) {
            instance = new Diagnostics();
        }
        return instance;
    }

    // 自己的输出往哪写：游戏日志，或者测试里接的收集器
    /** 把一行发到当前输出（游戏里就是聊天栏）：主动诊断、模组接口、规则库翻译都走它。 */
    public void emit(String line) {
        if (line == null || line.isEmpty()) {
            return;
        }
        try {
            output.accept(line);
        } catch (Throwable ignored) {
            // 输出端出问题不能反过来影响诊断本身
        }
    }

    public void setOutput(Consumer<String> sink) {
        this.output = sink == null ? s -> { } : sink;
    }

    public Path gameDir() {
        return gameDir;
    }

    public ClassIndex index() {
        return index;
    }

    public Map<String, ModSource> byModId() {
        return byModId;
    }

    public List<ModSource> sources() {
        return sources;
    }

    public Optional<Diagnosis.Report> lastReport() {
        return Optional.ofNullable(lastReport);
    }

    public String lastCrashSummary() {
        return lastCrashSummary;
    }

    public int capturedErrors() {
        return capturedErrors.get();
    }

    public int capturedFatals() {
        return capturedFatals.get();
    }

    public List<String> recentVerdicts() {
        synchronized (recentVerdicts) {
            return List.copyOf(recentVerdicts);
        }
    }

    // 建索引

    // 装一份别处建好的模组清单。Mod 自己走 reindex() 去发现模组；
    // 这个入口是给已经知道清单的调用方用的，比如没有 FML 运行时的验证台
    public synchronized void adoptIndex(List<ModSource> newSources) {
        List<ModSource> copy = List.copyOf(newSources);
        ClassIndex built = Analyzer.buildIndex(copy);
        this.sources = copy;
        this.index = built;
        this.byModId = ModSource.indexByModId(copy);
        // 清单交到手里就等于索引建好了。不把 armed 打开的话，排着队的分析会在
        // runAnalysis 开头直接返回，验证台和外部调用方永远等不到结论
        armImmediateAnalysis();
    }

    // 已经采集到的那些行，原样返回，只读
    public List<String> logWindowSnapshot() {
        return window.snapshot();
    }

    // 游戏目录。FML 说不上来时就退回当前工作目录
    public Path resolveGameDir() {
        Path cached = gameDir;
        if (cached != null) {
            return cached;
        }
        Path resolved = null;
        try {
            // 交给各轨道的加载器实现：Forge 和 NeoForge 的取法不一样
            resolved = Loader.env().gameDir();
        } catch (Throwable ignored) {
            // 走下面的兜底逻辑
        }
        if (resolved == null || !Files.isDirectory(resolved)) {
            resolved = Analyzer.findGameDir(java.nio.file.Paths.get(""))
                    .orElse(java.nio.file.Paths.get("").toAbsolutePath());
        }
        gameDir = resolved;
        return resolved;
    }

    // 按 FML 自己的模组列表重建索引，这样不在 mods 目录里的 jar
    //（开发环境、内嵌 jar）也能覆盖到
    public synchronized void reindex(boolean async, Runnable whenDone) {
        reindex(async, whenDone, true);
    }

    // force 为 false 时，mods 目录没动过就不重建。
    // 启动那次全靠这个：模组多的整合包有几百个 jar，一个个解开读一遍要好几秒，
    // 而绝大多数启动模组根本没换过，重扫一遍纯属白等
    public synchronized void reindex(boolean async, Runnable whenDone, boolean force) {
        if (indexing) {
            return;
        }
        if (!force && index != null && modsStamp().equals(indexStamp)) {
            if (whenDone != null) {
                whenDone.run();
            }
            return;
        }
        indexing = true;
        Runnable job = () -> {
            try {
                doReindex();
            } catch (Throwable t) {
                output.accept(Oba.LOG_PREFIX + Lang.get("cmd.badPath", t));
            } finally {
                indexing = false;
                if (whenDone != null) {
                    whenDone.run();
                }
            }
        };
        if (async) {
            scheduler.execute(job);
        } else {
            job.run();
        }
    }

    // 加载器本体、Minecraft 自己、启动器和 libraries/ 下的库都不是"模组"。
    // NeoForge 会把 neoforge-*-universal.jar 也当一个 mod 交出来，收进索引以后
    // 归因就会算到 neoforge 头上——实机 1.20.5 上真这么干过：可信度 99% 指着加载器自己
    private static boolean isPlatformJar(Path file) {
        String path = file.toString().replace('\\', '/').toLowerCase(Locale.ROOT);
        if (path.contains("/libraries/")) {
            return true;
        }
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.startsWith("neoforge-") || name.startsWith("forge-")
                || name.startsWith("minecraft") || name.startsWith("client-extra")
                || name.startsWith("bootstraplauncher") || name.startsWith("securejarhandler")
                || name.startsWith("fmlcore") || name.startsWith("fmlloader")
                || name.startsWith("javafmllanguage") || name.startsWith("lowcodelanguage")
                || name.startsWith("mclanguage");
    }

    private void doReindex() {
        long start = System.currentTimeMillis();
        java.util.LinkedHashSet<Path> files = new java.util.LinkedHashSet<>();
        try {
            for (LoadedMod mod : Loader.env().mods()) {
                try {
                    Path file = mod.file();
                    if (file != null) {
                        Path abs = file.toAbsolutePath().normalize();
                        // NeoForge 交出来的是联合文件系统里的虚拟路径，落不到磁盘上的不算
                        if (Files.isRegularFile(abs) && !isPlatformJar(abs)) {
                            files.add(abs);
                        }
                    }
                } catch (Throwable ignored) {
                    // 解析不了的条目就不进索引，没别的办法
                }
            }
        } catch (Throwable t) {
            output.accept(Oba.LOG_PREFIX + Lang.get("mod.indexFailed", t));
        }
        // 加载器给的列表不一定全（有的版本只肯给虚拟路径），磁盘上的 jar 才是准的
        try (java.util.stream.Stream<Path> stream = Files.list(resolveGameDir().resolve("mods"))) {
            stream.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .filter(Files::isRegularFile)
                    .filter(p -> !isPlatformJar(p))
                    .sorted()
                    .forEach(p -> files.add(p.toAbsolutePath().normalize()));
        } catch (Exception ignored) {
            // 目录不存在就是没装模组，索引里只剩加载器交代的那几个
        }
        List<ModSource> found = scan(new ArrayList<>(files));
        ClassIndex built = Analyzer.buildIndex(found);
        this.sources = List.copyOf(found);
        this.index = built;
        this.byModId = ModSource.indexByModId(this.sources);
        this.indexStamp = modsStamp();
        long ms = System.currentTimeMillis() - start;
        output.accept(Oba.LOG_PREFIX + Lang.get("mod.indexDone",
                sources.size(), built.classCountTotal(), built.packageCountTotal(), ms));
        // 索引建好之前撞上的致命错误，现在可以给一份像样的结论了
        if (verdictPending) {
            verdictPending = false;
            scheduler.execute(this::runAnalysis);
        }
    }

    // 挨个解开 jar、读类名列表，是全流程里最费时间的一段。
    // 模组一多就按核数并行开，顺序保持和输入一致，结论里点名的先后才不会变
    private static List<ModSource> scan(List<Path> files) {
        List<ModSource> out = new ArrayList<>(files.size());
        if (files.isEmpty()) {
            return out;
        }
        if (files.size() < 8) {
            for (Path f : files) {
                ModSource s = scanOne(f);
                if (s != null) {
                    out.add(s);
                }
            }
            return out;
        }
        int threads = Math.max(2, Math.min(8, Runtime.getRuntime().availableProcessors()));
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "oba-index");
            t.setDaemon(true);
            // 建索引同样提优先级：它越早做完，致命错误的结论就能越早补上
            t.setPriority(Math.min(Thread.MAX_PRIORITY, Thread.NORM_PRIORITY + 2));
            return t;
        });
        try {
            List<java.util.concurrent.Future<ModSource>> futures = new ArrayList<>(files.size());
            for (Path f : files) {
                futures.add(pool.submit(() -> scanOne(f)));
            }
            for (java.util.concurrent.Future<ModSource> future : futures) {
                try {
                    ModSource s = future.get();
                    if (s != null) {
                        out.add(s);
                    }
                } catch (Throwable ignored) {
                    // 单个 jar 读坏了不该拖垮整份索引
                }
            }
        } finally {
            pool.shutdownNow();
        }
        return out;
    }

    private static ModSource scanOne(Path file) {
        try {
            return ModSource.of(file);
        } catch (Throwable t) {
            return null;
        }
    }

    // mods 目录的指纹：文件名 + 大小 + 修改时间。
    // 用来判断"这一份索引还新不新鲜"，比全量重扫便宜得多
    private String modsStamp() {
        Path dir = resolveGameDir().resolve("mods");
        StringBuilder sb = new StringBuilder();
        try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
            List<Path> jars = stream
                    .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".jar"))
                    .sorted()
                    .toList();
            for (Path p : jars) {
                sb.append(p.getFileName()).append('|');
                try {
                    sb.append(Files.size(p)).append('|').append(Files.getLastModifiedTime(p).toMillis());
                } catch (Exception ignored) {
                    // 读不到属性的就不参与指纹，大不了下次重建
                }
                sb.append('\n');
            }
        } catch (Exception ignored) {
            // 目录不存在就当作空
        }
        return Integer.toHexString(sb.toString().hashCode()) + ":" + sb.length();
    }

    private static boolean containsPath(List<ModSource> list, Path p) {
        for (ModSource s : list) {
            if (s.path().equals(p.toAbsolutePath().normalize())) {
                return true;
            }
        }
        return false;
    }

    // 收日志

    // 每采集到一行就会调一次，所以这里要便宜。
    //
    // source 说明这行是从哪条路来的： "appender"（进程内的 log4j 采集器）
    // 还是 "watcher"（盯 logs/latest.log 的文件监听）。两条路默认都开着，
    // 同一条日志会各来一份：appender 给的是消息正文，文件那行还带着
    // [时间] [线程/级别] [logger/] 前缀，直接比字符串对不上。
    // 两路都进窗口的话，同一段栈帧会被数两次，分数虚高一截（审查实测 55% 变 99%）。
    // 所以按「去掉前缀之后的正文」在 8 秒内做跨来源去重，后到的那份不再进窗口。
    public void onLogLine(String line, boolean error, boolean fatal) {
        onLogLine(line, error, fatal, "appender");
    }

    public void onLogLine(String line, boolean error, boolean fatal, String source) {
        if (line == null || line.isEmpty()) {
            return;
        }
        if (isSelfOutput(line)) {
            return;
        }
        String src = source == null ? "appender" : source;
        // appender 一条消息里可能带好几个换行（异常消息本身带换行），文件那边逐行来
        for (String part : line.split("\r\n|\n|\r", -1)) {
            if (part.isEmpty() || isSelfOutput(part)) {
                continue;
            }
            if (isDuplicateFromOtherSource(part, src)) {
                continue;
            }
            acceptLine(part, error, fatal);
        }
    }

    // 收下一行：进窗口、记数、按严重程度排分析
    private void acceptLine(String line, boolean error, boolean fatal) {
        window.add(line, error || fatal || looksLikeStackLine(line));
        if (error) {
            capturedErrors.incrementAndGet();
        }
        if (fatal) {
            capturedFatals.incrementAndGet();
            if (armed) {
                // 已经是致命错误，多半马上就崩了。等去抖动可能等不到进程退出，
                // 所以立刻出一份结论。注意只能排到分析线程上：这里是 log4j 的
                // appender 线程，直接跑分析会把整个游戏的日志写盘堵住
                scheduleImmediateAnalysis();
            } else {
                // 索引还没建好就出错了。这时候分析只会得到一份"没有栈帧能归属到模组"的
                // 结论，先记下来，等索引建好再补一次
                verdictPending = true;
            }
            return;
        }
        if (error) {
            // 不一定致命但也是错误的行同样值得看一眼，靠去抖动让一串报错只出一份报告。
            // 但每帧都刷的同一条错误不能这么算：只累计次数，不再排分析
            if (isRepeat(line)) {
                suppressedErrorLines++;
            } else if (!dev.oba.config.ObaConfig.get().bool("diag.log.fatalOnly", false)) {
                // diag.log.fatalOnly=true：ERROR 行照样进窗口，但不排队分析，只等 FATAL
                scheduleAnalysis();
            }
        }
    }

    // 异常栈里那些以 tab 开头的帧、Caused by / Suppressed 行，也是要留下来的证据
    private static boolean looksLikeStackLine(String line) {
        return line.startsWith("\tat ") || line.startsWith("Caused by:") || line.startsWith("Suppressed:")
                || line.startsWith("\t... ") || line.startsWith("... ") || line.startsWith("at ");
    }

    // 跨来源去重用的最近记录
    private static final long CROSS_SOURCE_WINDOW_MILLIS = 8000L;
    private static final int CROSS_SOURCE_MAX = 4000;

    private record SeenLine(String norm, String source, long at) {
    }

    private final java.util.ArrayDeque<SeenLine> seenLines = new java.util.ArrayDeque<>();
    private final Object seenLock = new Object();

    // 去掉 [时间] [线程/级别] [logger/] 前缀后的正文。appender 给的本来就是正文，
    // 文件里那行去掉前缀也应该得到同一串字，这样两条路才对得上
    static String normLine(String line) {
        String s = LOG_PREFIX_PATTERN.matcher(line).replaceFirst("");
        while (s.startsWith(":") || s.startsWith(" ")) {
            s = s.substring(1);
        }
        return s.trim();
    }

    // 另一路在 8 秒内已经收过这行正文的话返回 true，并顺手把这次也记下
    private boolean isDuplicateFromOtherSource(String line, String source) {
        String norm = normLine(line);
        if (norm.isEmpty()) {
            return false;
        }
        long now = System.currentTimeMillis();
        // 对象在锁外建好：类加载不能发生在持锁的时候（见构造函数里的预热说明）
        SeenLine entry = new SeenLine(norm, source, now);
        synchronized (seenLock) {
            while (!seenLines.isEmpty() && now - seenLines.peekFirst().at() > CROSS_SOURCE_WINDOW_MILLIS) {
                seenLines.pollFirst();
            }
            for (SeenLine s : seenLines) {
                if (!s.source().equals(source) && s.norm().equals(norm)) {
                    return true;
                }
            }
            seenLines.addLast(entry);
            while (seenLines.size() > CROSS_SOURCE_MAX) {
                seenLines.pollFirst();
            }
            return false;
        }
    }

    // 判断这一行是不是刚才那条的重复。日志里每帧刷的那条错误，时间戳和线程名会变，
    // 正文是一模一样的，所以比正文。窗口内重复的返回 true，调用方只累计不排分析
    private boolean isRepeat(String line) {
        String excerpt = LOG_PREFIX_PATTERN.matcher(line).replaceFirst("");
        long now = System.currentTimeMillis();
        synchronized (repeatLock) {
            boolean same = excerpt.equals(lastErrorExcerpt)
                    && now - lastErrorMillis < REPEAT_WINDOW_MILLIS;
            lastErrorExcerpt = excerpt;
            lastErrorMillis = now;
            return same;
        }
    }

    // 判断这一行是不是我们自己打出来的。
    // 实机踩过两次坑：一是我们往日志里写的结论会被文件监听读回来，正文里的
    // {@code java.lang.XxxException} 看着就是异常开头；二是 {@code /oba analyze}
    // 的结果会走聊天栏渲染一遍，那一份连日志前缀都没有，只有 {@code [CHAT]}。
    // 这两种都会当成新错误再分析一遍，滚出一串越来越大的报告。
    public static boolean isSelfOutput(String line) {
        if (line.contains(Oba.LOG_PREFIX)) {
            return true;
        }
        // 聊天栏渲染的行不进窗口。模组往聊天栏发言的情况很少，
        // 但自己诊断自己这个坑一定会踩，先挡掉
        return line.contains("[CHAT]");
    }

    // 致命错误立刻分析，而不是等去抖动。装好索引之后才启用，
    // 否则模组还没加载完就分析，只会得到一份没有归属结果的报告
    public void armImmediateAnalysis() {
        armed = true;
        if (verdictPending) {
            verdictPending = false;
            scheduleImmediateAnalysis();
        }
    }

    private void runAnalysis() {
        if (!armed) {
            return;
        }
        if (!analysisRunning.compareAndSet(false, true)) {
            // 上一次还没跑完。这次不能丢，稍后重试
            scheduler.schedule(this::runAnalysis, 200L, TimeUnit.MILLISECONDS);
            return;
        }
        try {
            Diagnosis.Report report = analyzeWindow();
            if (report != null) {
                announce(report);
            }
        } catch (Throwable t) {
            output.accept(Oba.LOG_PREFIX + Lang.get("mod.analysisFailed", t));
        } finally {
            analysisRunning.set(false);
            if (verdictPending) {
                verdictPending = false;
                scheduleImmediateAnalysis();
            }
        }
    }

    // 致命错误要走这条：只负责排到分析线程，调用方（log4j 的 appender 线程）立刻返回。
    // 去抖排着的那次如果还没开始，直接取消换成「马上」—— 否则 FATAL 会被
    // 2.5 秒前那条 ERROR 的去抖压住，进程退出前可能根本等不到结论
    private void scheduleImmediateAnalysis() {
        synchronized (schedLock) {
            if (pendingAnalysis != null) {
                pendingAnalysis.cancel(false);
            }
            pendingAnalysis = scheduler.schedule(this::runAnalysis, 0L, TimeUnit.MILLISECONDS);
        }
    }

    private void scheduleAnalysis() {
        synchronized (schedLock) {
            if (pendingAnalysis != null && !pendingAnalysis.isDone() && !pendingAnalysis.isCancelled()) {
                return;
            }
            pendingAnalysis = scheduler.schedule(this::runAnalysis, DEBOUNCE_MILLIS, TimeUnit.MILLISECONDS);
        }
    }

    // 用引擎跑一遍当前日志窗口。
    //
    // 光看日志窗口是不够的：模组加载阶段失败时，真正带栈帧的异常只写进
    // crash-reports 下的文件，latest.log 里只有一行"Mod Loading has failed"。
    // 而且加载阶段的报错发生在启动早期，等日志窗口滚过 400 行，
    // 那几帧就被挤出去了 —— 实测出现过第一次分析能定位到元凶、
    // 之后的几次反而说"没有栈帧能归属到某个模组"的情况。
    //
    // 所以分两步：先按日志窗口分析；如果什么都没归属到，而本次运行又落了
    // 崩溃报告，就改用崩溃报告本身再分析一次。崩溃报告是完整文档，
    // 不受窗口滚动影响，这才是可靠的证据来源。
    public Diagnosis.Report analyzeWindow() {
        List<String> lines = new ArrayList<>(window.snapshot());
        if (lines.isEmpty()) {
            return null;
        }

        // 先把上一次的结论留下来：下面这次分析会把 lastReport 顶掉
        Diagnosis.Report previous = lastReport;

        Diagnosis.Report fromWindow = analyzeLines(lines, "report.subject.gameLog");
        if (fromWindow != null && fromWindow.primarySuspect() != null) {
            return fromWindow;
        }

        // 日志窗口没定位到元凶时，不要急着用这份"什么都没找到"的结论
        // 覆盖掉上一次已经定位到元凶的结果：帧滚出窗口之后，
        // 后续的窗口分析本来就会逐步失去证据，越分析越不准。
        if (previous != null && previous.primarySuspect() != null
                && capturedErrors.get() + capturedFatals.get() > 0) {
            return previous;
        }

        // 本次运行落了崩溃报告的话，改用崩溃报告本身再分析一次。
        // 它是完整文档，不受日志窗口滚动影响，是更可靠的证据来源
        Path crash = newestSessionCrashReport();
        if (crash != null) {
            try {
                Diagnosis.Report fromCrash = analyzeFile(crash);
                if (fromCrash != null && fromCrash.primarySuspect() != null) {
                    return fromCrash;
                }
            } catch (Throwable ignored) {
                // 读不出来就还是用日志窗口的结果
            }
        }
        return fromWindow;
    }

    // 本次运行期间新落下来的崩溃报告里最新的那一份，没有就返回 null
    private Path newestSessionCrashReport() {
        Path best = null;
        for (Path p : reporter.newCrashReports()) {
            if (best == null || p.getFileName().toString().compareTo(best.getFileName().toString()) > 0) {
                best = p;
            }
        }
        return best;
    }

    // 把一组行喂给引擎跑一遍
    private Diagnosis.Report analyzeLines(List<String> lines, String subjectKey) {
        Analyzer.Options opt = new Analyzer.Options();
        opt.index = index;
        opt.byModId = byModId;
        opt.detectMcreator = false;
        opt.subjectKey = subjectKey;
        opt.subjectArgs = java.util.List.of(lines.size());
        opt.titleKey = "report.title.runtime";
        // 规则库如果加载了，先按 skip 丢掉噪音行、按 mask 抹掉路径和数字：
        // 这一步在归因之前，作用是把「同一个问题在不同机器上长得不一样」压成一种写法
        dev.oba.rules.RulePack pack = dev.oba.rules.RulePack.active();
        java.util.List<String> prepared = lines;
        if (pack != null && pack.loaded()
                && dev.oba.config.ObaConfig.get().bool("rules.attribution", true)) {
            java.util.List<String> filtered = new java.util.ArrayList<>(lines.size());
            for (String line : lines) {
                if (!pack.drops(line)) {
                    filtered.add(pack.maskOnly(line));
                }
            }
            prepared = filtered;
        }
        Diagnosis.Report report = Analyzer.analyze(String.join("\n", prepared), opt);
        report.scannedMods().clear();
        report.scannedMods().addAll(sources);
        report.environment().put("__classes", String.valueOf(index.classCountTotal()));
        this.lastReport = report;
        if (report.primarySuspect() != null) {
            this.culpritReport = report;
        }
        return report;
    }

    // 完整分析用户指定的文件
    public Diagnosis.Report analyzeFile(Path file) throws IOException {
        Analyzer.Options opt = new Analyzer.Options();
        opt.index = index;
        opt.byModId = byModId;
        opt.detectMcreator = true;
        opt.subject = file.toString();
        opt.titleKey = "report.title.log";
        Diagnosis.Report report = Analyzer.analyzeFile(file, opt);
        report.scannedMods().clear();
        report.scannedMods().addAll(sources);
        report.environment().put("__classes", String.valueOf(index.classCountTotal()));
        this.lastReport = report;
        if (report.primarySuspect() != null) {
            this.culpritReport = report;
        }
        return report;
    }

    // 分析磁盘上最新的崩溃报告，有的话
    public Optional<Diagnosis.Report> analyzeNewestCrashReport() {
        Optional<Path> crash = Analyzer.newestCrashReport(resolveGameDir());
        if (crash.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(analyzeFile(crash.get()));
        } catch (IOException e) {
            output.accept(Oba.LOG_PREFIX + Lang.get("mod.readFailed", e.getMessage()));
            return Optional.empty();
        } catch (Throwable t) {
            // 分析器里的任何意外都不该往上冒：调用点是启动钩子，没人接得住，
            // 一条读不懂的路径就能把整个服务端带崩（1.1.0 上真出过）
            output.accept(Oba.LOG_PREFIX + Lang.get("mod.analysisFailed", t));
            return Optional.empty();
        }
    }

    // 往日志里打一句简短结论，完整报告留着随时可查
    private void announce(Diagnosis.Report report) {
        Diagnosis.Finding primary = report.primarySuspect();
        StackTraceParser.AttributedFrame frame = null;
        StringBuilder sb = new StringBuilder();
        if (primary == null) {
            if (report.issues().isEmpty()) {
                return;
            }
            Diagnosis.KnownIssue first = report.issues().get(0);
            sb.append(Oba.LOG_PREFIX)
              .append(Lang.get("mod.capturedNoOwner", first.title(), first.detail()));
        } else {
            sb.append(Oba.LOG_PREFIX)
              .append(Lang.get("mod.locate", primary.display(), primary.fileName()));
            frame = primary.firstLocatedFrame();
            if (frame != null) {
                sb.append("\n").append(Oba.LOG_PREFIX).append(Lang.get("mod.location", frame.location()));
            }
            sb.append("\n").append(Oba.LOG_PREFIX).append(Lang.get("mod.confidence",
                    primary.confidence().label(), Diagnosis.Confidence.percent(primary.score())));
            if (!primary.throwables().isEmpty()) {
                sb.append("\n").append(Oba.LOG_PREFIX)
              .append(Lang.get("mod.exception", primary.throwables().get(0)));
            }
            sb.append("\n").append(Oba.LOG_PREFIX)
              .append(Lang.get("mod.reportHint"));
            lastCrashSummary = primary.fileName() + " → " + (frame == null ? "?" : frame.location());
        }
        // 同一条结论五分钟内只播一次。一帧刷一条的错误会让这里一秒被调三十次，
        // 每次都播一遍就等于自己把日志刷爆；中间攒下的重复次数留着下次一起报。
        // 键里只放稳定的部分：异常类型（冒号之前）+ 元凶文件 + 第一个可定位栈帧。
        // 完整异常消息里有版本号、模块名和类名，同一次配置读取失败每行都不一样，
        // 拿它当键等于每次都算新结论 —— 服务端实测同一份 balm 配置错误 25 秒播了六遍
        String kind = primary == null || primary.throwables().isEmpty()
                ? "?"
                : LogAnalyzer.exceptionKind(primary.throwables().get(0));
        String where = frame == null ? "?" : frame.location();
        String verdictKey = primary == null
                ? "issues:" + (report.issues().isEmpty() ? "" : report.issues().get(0).rule())
                : primary.fileName() + "|" + kind + "|" + where;
        int repeats;
        synchronized (announceLock) {
            long now = System.currentTimeMillis();
            Long seen = announcedAt.get(verdictKey);
            if (seen != null && now - seen < ANNOUNCE_WINDOW_MILLIS) {
                suppressedByKey.merge(verdictKey, 1, Integer::sum);
                return;
            }
            repeats = suppressedByKey.getOrDefault(verdictKey, 0);
            suppressedByKey.remove(verdictKey);
            announcedAt.put(verdictKey, now);
            while (announcedAt.size() > ANNOUNCE_KEYS) {
                String eldest = announcedAt.keySet().iterator().next();
                announcedAt.remove(eldest);
            }
            while (suppressedByKey.size() > ANNOUNCE_KEYS) {
                String eldest = suppressedByKey.keySet().iterator().next();
                suppressedByKey.remove(eldest);
            }
        }
        // 出了事就把完整报告落到 logs 目录，玩家什么都不用做。
        // 只有警告级别、又没指出任何模组的那种命中不值得单开一个文件：
        // 实机上"着色器缺采样器"这类每帧一条的 WARN 会让每次启动都多一份没人看的报告
        boolean worthAFile = primary != null || report.issues().stream().anyMatch(
                issue -> issue.severity() == Diagnosis.Severity.FATAL
                        || issue.severity() == Diagnosis.Severity.ERROR);
        Path written = worthAFile ? reporter.writeIfNew(report, Lang.get("report.reason.crash")) : null;
        if (written != null) {
            sb.append("\n").append(Oba.LOG_PREFIX).append(Lang.get("report.written", written));
        }
        if (repeats > 0) {
            sb.append("\n").append(Oba.LOG_PREFIX).append(Lang.get("mod.sameVerdict", repeats));
        }
        String text = sb.toString();
        output.accept(text);
        synchronized (recentVerdicts) {
            recentVerdicts.add(text);
            while (recentVerdicts.size() > 20) {
                recentVerdicts.remove(0);
            }
        }
    }

    // 检查这次运行期间有没有新落下来的崩溃报告，有就分析并出一份报告。
    // F3+C 那种手动调试崩溃完全不经过日志：异常不走 log4j2，聊天栏和 latest.log
    // 里一个字都没有，只有 crash-reports 下多了一个文件。不在退出时补这一刀，
    // 这类崩溃就只能被整个漏掉。
    public Diagnosis.Report pickUpNewCrashReports() {
        Diagnosis.Report picked = null;
        for (Path crash : reporter.newCrashReports()) {
            try {
                Diagnosis.Report report = analyzeFile(crash);
                picked = report;
                applySeverityFloor(report);
                Path written = reporter.write(report, Lang.get("report.reason.newCrash"));
                output.accept(Oba.LOG_PREFIX + Lang.get("report.crashFound", crash));
                if (written != null) {
                    output.accept(Oba.LOG_PREFIX + Lang.get("report.written", written));
                }
            } catch (Throwable t) {
                output.accept(Oba.LOG_PREFIX
                        + Lang.get("report.crashFailed", crash, String.valueOf(t)));
            }
        }
        return picked;
    }

    // 手动把最近一份报告写进 logs 目录，游戏内命令用。
    public Path writeReportNow() {
        Diagnosis.Report report = lastReport;
        if (report == null) {
            report = analyzeWindow();
        }
        return reporter.write(report, Lang.get("report.reason.manual"));
    }

    // 游戏退出时兜底写一份，保证这次会话的诊断结果留得下来。
    public void writeReportOnExit() {
        dev.oba.config.ObaConfig cfg = dev.oba.config.ObaConfig.get();
        // report.onExit=false 就别写了：模板里列了这个开关，但之前没人读它
        if (!cfg.bool("report.onExit", true)) {
            return;
        }
        // 先看有没有新崩溃报告。日志里什么都抓不到的那种（比如 F3+C），
        // 以及模组加载阶段只把栈帧写进报告文件、日志里只有一行的那种，
        // 都只能靠这一步补上。diag.log=false 表示整条日志诊断链路关掉，这一步也跳过
        Diagnosis.Report picked = cfg.bool("diag.log", true)
                ? pickUpNewCrashReports()
                : null;
        Diagnosis.Report report;
        if (picked != null) {
            // 这一次运行新落下来的崩溃报告（F3+C 手动崩溃、加载阶段崩掉）就是本次的结论。
            // 以前这里还会拿 culpritReport 兜底，结果旧故障把新崩溃顶掉了：
            // F3+C 报告明明没有指向模组，磁盘上却写成上一次的元凶
            report = picked;
        } else {
            report = lastReport;
            // 最后一次分析没点出元凶、但之前点出过，就写之前那一份
            if ((report == null || report.primarySuspect() == null) && culpritReport != null) {
                report = culpritReport;
            }
        }
        if (report == null) {
            // 什么都没分析过（比如刚进主菜单就退出），这时才真的没东西可写。
            // 注意不能拿"捕获到多少条错误"当条件：崩溃报告里已经带着
            // 完整的异常和栈帧，但日志侧可能一条 ERROR 都没记下来，
            // 那样会把最有用的一份报告挡掉
            return;
        }
        applySeverityFloor(report);
        Path written = reporter.writeOnShutdown(report);
        if (written != null) {
            output.accept(Oba.LOG_PREFIX + Lang.get("report.written", written));
        }
    }

    // report.minSeverity：低于这个级别的问题不进报告文件（默认 warn）。
    // 模板里早就有这个键，可之前写报告时根本不看它。等级越靠前越严重
    private static int severityRank(Diagnosis.Severity s) {
        if (s == null) {
            return 3;
        }
        switch (s) {
            case FATAL: return 0;
            case ERROR: return 1;
            case WARN: return 2;
            default: return 3;
        }
    }

    private static int severityFloorRank(String floor) {
        if (floor == null) {
            return 2;
        }
        switch (floor.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "fatal": return 0;
            case "error": return 1;
            case "info": case "debug": return 3;
            default: return 2;
        }
    }

    static void applySeverityFloor(Diagnosis.Report report) {
        if (report == null || report.issues().isEmpty()) {
            return;
        }
        int floor = severityFloorRank(
                dev.oba.config.ObaConfig.get().text("report.minSeverity", "warn"));
        report.issues().removeIf(i -> severityRank(i.severity()) > floor);
    }

    // 报告会写到哪，状态命令里显示用。
    public Path reportDirectory() {
        return reporter.reportDir();
    }

    // 点出过元凶的那一份，没有就是 null
    Diagnosis.Report culpritReport() {
        return culpritReport;
    }

    // 记下启动时已有的崩溃报告
    public void rememberExistingCrashReports() {
        reporter.rememberExistingCrashReports();
    }

    // 点出元凶的那一刻，记下当时累计的错误条数。
    // 之后如果又冒出新的错误，说明可能是另一个独立故障，空结论就允许覆盖了
    void markVerdict() {
        errorsAtVerdict.set(capturedErrors.get() + capturedFatals.get());
    }

    // 点出元凶之后又出现了新的错误行吗
    boolean hasNewErrorsSinceVerdict() {
        int at = errorsAtVerdict.get();
        return at >= 0 && capturedErrors.get() + capturedFatals.get() > at;
    }

    // 这次运行期间新出现的崩溃报告
    public java.util.List<Path> newCrashReports() {
        return reporter.newCrashReports();
    }

    // 某个模组涉及到的图形类问题，游戏内 info 命令要显示
    public java.util.List<Diagnosis.GraphicsIssue> graphicsIssuesFor(ModSource s) {
        if (s == null || lastReport == null) {
            return java.util.List.of();
        }
        java.util.List<Diagnosis.GraphicsIssue> out = new java.util.ArrayList<>();
        java.util.Set<dev.oba.core.GraphicsMods.Family> fams =
                dev.oba.core.GraphicsMods.familiesOf(s);
        for (Diagnosis.GraphicsIssue gi : lastReport.graphicsIssues()) {
            if (gi.kind() == Diagnosis.GraphicsIssue.Kind.FAMILY_CONFLICT) {
                // 只有这个文件确实属于那一族，才算跟它有关
                for (dev.oba.core.GraphicsMods.Family f : fams) {
                    if (f.key().equals(gi.canonicalId())) {
                        out.add(gi);
                        break;
                    }
                }
            } else if (gi.kind() == Diagnosis.GraphicsIssue.Kind.MISSING_PARTNER) {
                if (s.fileName().equals(gi.fileName())) {
                    out.add(gi);
                }
            }
        }
        return out;
    }

    // 给验证台看的：最近分析出的那份报告
    public Diagnosis.Report lastReportForTest() {
        return lastReport;
    }

    // 盯文件

    // 把 logs/latest.log 当第二个来源盯着。进程内的日志采集器已经覆盖了，
    // 这里主要是采集器挂不上时的兜底
    public synchronized void startTailing() {
        try {
            Path log = resolveGameDir().resolve("logs/latest.log");
            if (!Files.isRegularFile(log)) {
                return;
            }
            LogWatcher watcher = new LogWatcher(log, event -> {
                // 文件里同样会出现我们自己写进去的结论。这里必须和进程内采集器用同一个
                // 判断挡掉，否则结论会被读回来当成新错误再分析一遍，滚出一串
                // 越嵌越大的报告（实机在 1.21.1 上踩到过，一秒能滚几十行）
                if (isSelfOutput(event.line())) {
                    return;
                }
                // 和进程内采集器走同一条路径：同一事件会在 8 秒内被两路
                // 各交一次（appender 一条含多行，文件逐行），由 onLogLine 里的跨来源
                // 去重挡掉后到的那份；两路都直塞窗口的话，栈帧会被数两遍
                Diagnosis.Severity sev = event.isIssue() ? event.issue().severity() : null;
                boolean fatal = sev == Diagnosis.Severity.FATAL;
                boolean error = sev == Diagnosis.Severity.ERROR || fatal;
                onLogLine(event.line(), error, fatal, "watcher");
            }, 400);
            watcher.startDaemon("Oba-logwatch");
            watchers.add(watcher);
            output.accept(Oba.LOG_PREFIX + Lang.get("mod.tailingStarted", log));
        } catch (Throwable t) {
            output.accept(Oba.LOG_PREFIX + Lang.get("mod.tailingFailed", t));
        }
    }

    // 日志窗口当前有多少行，状态里显示用
    public int windowSize() {
        return window.size();
    }

    // 进程信息加上 Oba 自己的计数
    public Map<String, String> statusFacts() {
        Map<String, String> out = new LinkedHashMap<>(ProcessProbe.processFacts());
        out.put(Lang.get("status.indexedMods"), String.valueOf(sources.size()));
        out.put(Lang.get("status.indexedClasses"), String.valueOf(index.classCountTotal()));
        out.put(Lang.get("status.logWindow"), Lang.get("status.lines", windowSize(), LOG_WINDOW));
        out.put(Lang.get("status.captured"), Lang.get("status.errorLines", capturedErrors.get(), capturedFatals.get()));
        List<String> deadlocks = ProcessProbe.findDeadlockedThreads();
        out.put(Lang.get("status.deadlocks"), deadlocks.isEmpty() ? Lang.get("status.none") : String.join(", ", deadlocks));
        out.put(Lang.get("status.reportDir"), String.valueOf(reportDirectory()));
        return out;
    }

    // 渲染最近一份报告；没有的话说明为什么没有
    public String renderLastReport() {
        Diagnosis.Report report = lastReport;
        if (report == null) {
            return Lang.get("cmd.report.none");
        }
        return Reports.text(report, false);
    }

    // 存下看门狗给出的卡死结论（来自线程转储）
    public void keepStallReport(String verdict, Diagnosis.Report report) {
        this.lastReport = report;
        String frame = report.primarySuspect() == null ? "" : report.primarySuspect().fileName();
        if (!frame.isBlank()) {
            this.lastCrashSummary = Lang.get("mod.stall.executing", frame, "");
        }
        Path written = reporter.writeIfNew(report, Lang.get("report.reason.crash"));
        if (written != null) {
            verdict = verdict + "\n" + Oba.LOG_PREFIX + Lang.get("report.written", written);
        }
        output.accept(verdict);
        synchronized (recentVerdicts) {
            recentVerdicts.add(verdict);
            while (recentVerdicts.size() > 20) {
                recentVerdicts.remove(0);
            }
        }
    }

    // 游戏退出时把后台线程收掉
    public void shutdown() {
        for (LogWatcher w : watchers) {
            w.close();
        }
        watchers.clear();
        scheduler.shutdownNow();
    }

    // 装一个 JVM 关闭钩子。崩溃到 FML 都来不及收场时，
    // 事件可能不会触发，但关闭钩子基本都会跑，报告还能留下来。
    public void installExitHook() {
        try {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    writeReportOnExit();
                    // 报告落盘之后再留一份交接文件。附属进程只认这一份 JSON，
                    // 不用猜报告文件名，也不用解析那套给人看的排版。
                    // 写不进去就算了，这行在退出阶段不该再抛出去
                    Companion.writeHandoff(this);
                } catch (Throwable t) {
                    // 退出阶段，能写则写，写不了就算了。
                    // 这一句走 stderr 而不是 log4j2：此刻日志系统可能已经关了，
                    // 走日志的话这句本身就会丢掉
                    System.err.println(Oba.LOG_PREFIX + Lang.get("mod.exitHookFailed", t));
                }
            }, "Oba-exit"));
        } catch (Throwable ignored) {
            // 已经在关闭过程中，加不上钩子也无妨
        }
    }
}
