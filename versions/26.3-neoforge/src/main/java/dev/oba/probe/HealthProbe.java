package dev.oba.probe;

import dev.oba.core.Lang;
import dev.oba.core.ModSource;

import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 主动诊断：不看日志，直接量。
 *
 * <p>日志只能看见「已经说出来的话」，有些问题它根本不说：堆快到上限、GC 占掉一半 CPU、
 * 两个线程互相等、某个模组的访问转换器写了 {@code +f} 迟早要撞、上次崩溃留下的 hs_err 还没人看。
 * 这些在这里一次查完，给出同一套等级的结论。
 *
 * <p>所有检查都是只读的：不改文件、不改 JVM 状态、不写游戏内存。
 */
public final class HealthProbe {

    public enum Level {
        FATAL, ERROR, WARN, INFO;

        public String zh() {
            return switch (this) {
                case FATAL -> "致命";
                case ERROR -> "错误";
                case WARN -> "警告";
                case INFO -> "信息";
            };
        }
    }

    public record Finding(Level level, String rule, String title, String detail, String advice, List<String> suspects) {
    }

    public record Result(long atMillis, List<Finding> findings, String summary) {
        public boolean dirty() {
            return findings.stream().anyMatch(f -> f.level() == Level.FATAL || f.level() == Level.ERROR || f.level() == Level.WARN);
        }

        public long count(Level level) {
            return findings.stream().filter(f -> f.level() == level).count();
        }
    }

    private HealthProbe() {
    }

    /** 跑一遍全部检查。线程死锁这类会临时阻塞调用者几毫秒，所以别在主线程上频繁调用。 */
    public static Result run(Path gameDir, List<ModSource> mods, boolean scanAt) {
        List<Finding> out = new ArrayList<>();
        StringBuilder summary = new StringBuilder();
        summary.append(Runtime.getRuntime().availableProcessors()).append(" 核 · ");
        summary.append(System.getProperty("java.vm.name", "JVM")).append(' ');
        summary.append(System.getProperty("java.version", "?")).append(" · ");
        summary.append(Runtime.getRuntime().maxMemory() / (1024 * 1024)).append(" MB 上限");

        checkHeap(out);
        checkGc(out);
        checkDeadlock(out);
        checkBlocked(out);
        if (scanAt) {
            checkAccessTransformers(out, mods);
        }
        checkCrashFiles(out, gameDir);
        checkDuplicateMods(out, mods);
        checkModCount(out, mods);

        out.sort((a, b) -> a.level().ordinal() - b.level().ordinal());
        return new Result(System.currentTimeMillis(), out, summary.toString());
    }

    // ---- 各项检查 ----

    private static void checkHeap(List<Finding> out) {
        Runtime rt = Runtime.getRuntime();
        long max = rt.maxMemory();
        long used = rt.totalMemory() - rt.freeMemory();
        long maxMb = max / (1024 * 1024);
        if (maxMb < 1024) {
            out.add(new Finding(Level.ERROR, "probe.heap.small",
                    Lang.get("probe.heap.small.title"),
                    Lang.get("probe.heap.small.detail", maxMb, used / (1024 * 1024)),
                    Lang.get("probe.heap.small.advice", maxMb),
                    List.of()));
        } else if (maxMb < 2048) {
            out.add(new Finding(Level.WARN, "probe.heap.tight",
                    Lang.get("probe.heap.tight.title"),
                    Lang.get("probe.heap.tight.detail", maxMb),
                    Lang.get("probe.heap.tight.advice"),
                    List.of()));
        }
        double ratio = max <= 0 ? 0 : (double) used / max;
        if (ratio >= 0.90) {
            out.add(new Finding(Level.WARN, "probe.heap.pressure",
                    Lang.get("probe.heap.pressure.title"),
                    Lang.get("probe.heap.pressure.detail", Math.round(ratio * 100), used / (1024 * 1024), maxMb),
                    Lang.get("probe.heap.pressure.advice"),
                    List.of()));
        }
    }

    private static void checkGc(List<Finding> out) {
        long collections = 0;
        long millis = 0;
        List<String> names = new ArrayList<>();
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            collections += Math.max(0, gc.getCollectionCount());
            millis += Math.max(0, gc.getCollectionTime());
            names.add(gc.getName());
        }
        String joined = String.join(" + ", names);
        boolean serial = names.stream().anyMatch(n -> n.toLowerCase(Locale.ROOT).contains("serial") || n.toLowerCase(Locale.ROOT).contains("mark sweep"));
        if (serial) {
            out.add(new Finding(Level.WARN, "probe.gc.serial",
                    Lang.get("probe.gc.serial.title"),
                    Lang.get("probe.gc.serial.detail", joined),
                    Lang.get("probe.gc.serial.advice"),
                    List.of()));
        }
        if (millis > 20_000 && collections > 0) {
            long avg = millis / collections;
            if (avg >= 200) {
                out.add(new Finding(Level.WARN, "probe.gc.slow",
                        Lang.get("probe.gc.slow.title"),
                        Lang.get("probe.gc.slow.detail", avg, collections, millis / 1000),
                        Lang.get("probe.gc.slow.advice"),
                        List.of()));
            }
        }
        // 元空间：模组越多越容易顶到上限
        try {
            MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
            MemoryUsage nonHeap = mem.getNonHeapMemoryUsage();
            long usedMb = nonHeap.getUsed() / (1024 * 1024);
            long limitMb = nonHeap.getMax() <= 0 ? -1 : nonHeap.getMax() / (1024 * 1024);
            if (limitMb > 0 && usedMb * 100 / Math.max(1, limitMb) >= 85) {
                out.add(new Finding(Level.WARN, "probe.metaspace",
                        Lang.get("probe.metaspace.title"),
                        Lang.get("probe.metaspace.detail", usedMb, limitMb),
                        Lang.get("probe.metaspace.advice"),
                        List.of()));
            }
        } catch (Throwable ignored) {
        }
    }

    private static void checkDeadlock(List<Finding> out) {
        try {
            ThreadMXBean bean = ManagementFactory.getThreadMXBean();
            if (!bean.isSynchronizerUsageSupported()) {
                return;
            }
            long[] deadlocked = bean.findDeadlockedThreads();
            if (deadlocked == null || deadlocked.length == 0) {
                return;
            }
            List<String> suspects = new ArrayList<>();
            for (ThreadInfo info : bean.getThreadInfo(deadlocked, 8)) {
                if (info == null) {
                    continue;
                }
                StringBuilder sb = new StringBuilder();
                sb.append(info.getThreadName());
                if (info.getLockName() != null) {
                    sb.append(" 等 ").append(info.getLockName());
                }
                if (info.getLockOwnerName() != null) {
                    sb.append("（被 ").append(info.getLockOwnerName()).append(" 持有）");
                }
                suspects.add(sb.toString());
            }
            out.add(new Finding(Level.FATAL, "probe.deadlock",
                    Lang.get("probe.deadlock.title"),
                    Lang.get("probe.deadlock.detail", deadlocked.length),
                    Lang.get("probe.deadlock.advice"),
                    suspects));
        } catch (Throwable ignored) {
        }
    }

    private static void checkBlocked(List<Finding> out) {
        try {
            ThreadMXBean bean = ManagementFactory.getThreadMXBean();
            ThreadInfo[] all = bean.dumpAllThreads(false, false);
            int blocked = 0;
            for (ThreadInfo info : all) {
                if (info != null && info.getThreadState() == Thread.State.BLOCKED) {
                    blocked++;
                }
            }
            if (blocked >= 8) {
                out.add(new Finding(Level.WARN, "probe.blocked",
                        Lang.get("probe.blocked.title"),
                        Lang.get("probe.blocked.detail", blocked, all.length),
                        Lang.get("probe.blocked.advice"),
                        List.of()));
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * 访问转换器（AT）：现代加载器把 {@code public} 当默认追求，写成 {@code public+f} 会把字段强制成
     * final，多个模组同时这么改同一个目标时合并直接抛 {@code Invalid AT final conflicts}，
     * 而日志里往往只有一句异常、不点名是谁。这里直接翻每个 jar 的 cfg。
     */
    private static void checkAccessTransformers(List<Finding> out, List<ModSource> mods) {
        Map<String, List<String>> forced = new LinkedHashMap<>();
        for (ModSource mod : mods) {
            Path jar = mod.path();
            if (jar == null || !Files.isRegularFile(jar)) {
                continue;
            }
            List<String> lines = readAtFile(jar);
            if (lines.isEmpty()) {
                continue;
            }
            List<String> hard = new ArrayList<>();
            for (String line : lines) {
                String text = line.trim();
                if (text.isEmpty() || text.startsWith("#")) {
                    continue;
                }
                // 形如 "public+f net.minecraft.world.entity.player.Player inventory"
                if (text.contains("+f") || text.contains("-f")) {
                    hard.add(text);
                }
            }
            if (!hard.isEmpty()) {
                forced.put(mod.display() + " [" + mod.fileName() + "]", hard);
            }
        }
        if (forced.isEmpty()) {
            return;
        }
        List<String> suspects = new ArrayList<>();
        int total = 0;
        for (Map.Entry<String, List<String>> e : forced.entrySet()) {
            suspects.add(e.getKey() + "：" + String.join("；", e.getValue()));
            total += e.getValue().size();
        }
        Level level = forced.size() >= 2 ? Level.ERROR : Level.WARN;
        out.add(new Finding(level, "probe.at.forced_final",
                Lang.get("probe.at.title", forced.size()),
                Lang.get("probe.at.detail", total, forced.size()),
                Lang.get("probe.at.advice"),
                suspects));
    }

    private static List<String> readAtFile(Path jar) {
        try (ZipInputStream zin = new ZipInputStream(Files.newInputStream(jar), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zin.getNextEntry()) != null) {
                String name = entry.getName().toLowerCase(Locale.ROOT);
                if (!name.equals("meta-inf/accesstransformer.cfg") && !name.equals("meta-inf/accesstransformer.cfg".replace('/', '/'))) {
                    if (!name.endsWith("accesstransformer.cfg")) {
                        continue;
                    }
                }
                StringBuilder sb = new StringBuilder();
                byte[] buf = new byte[4096];
                int n;
                int guard = 0;
                while ((n = zin.read(buf)) > 0 && guard++ < 64) {
                    sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                }
                List<String> lines = new ArrayList<>();
                for (String line : sb.toString().split("\n")) {
                    lines.add(line.stripTrailing());
                }
                return lines;
            }
        } catch (Throwable ignored) {
        }
        return List.of();
    }

    private static void checkCrashFiles(List<Finding> out, Path gameDir) {
        if (gameDir == null) {
            return;
        }
        List<Path> hits = new ArrayList<>();
        try (Stream<Path> stream = Files.list(gameDir)) {
            stream.filter(p -> {
                String n = p.getFileName().toString();
                return n.startsWith("hs_err_pid") || n.startsWith("replay_pid");
            }).forEach(hits::add);
        } catch (IOException ignored) {
        }
        if (hits.isEmpty()) {
            return;
        }
        List<String> suspects = new ArrayList<>();
        for (Path p : hits) {
            String head = "";
            try {
                List<String> lines = Files.readAllLines(p, StandardCharsets.ISO_8859_1);
                for (String line : lines) {
                    if (line.startsWith("#  EXCEPTION") || line.startsWith("# java.lang.") || line.contains("SIGSEGV")) {
                        head = line.replaceFirst("^#\\s*", "");
                        break;
                    }
                }
            } catch (Throwable ignored) {
            }
            suspects.add(p.getFileName() + (head.isEmpty() ? "" : "：" + head));
        }
        out.add(new Finding(Level.FATAL, "probe.jvm.hs_err",
                Lang.get("probe.hs_err.title", hits.size()),
                Lang.get("probe.hs_err.detail"),
                Lang.get("probe.hs_err.advice"),
                suspects));
    }

    private static void checkDuplicateMods(List<Finding> out, List<ModSource> mods) {
        Map<String, List<String>> byId = new HashMap<>();
        for (ModSource mod : mods) {
            for (String id : mod.modIds()) {
                byId.computeIfAbsent(id.toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(mod.fileName());
            }
        }
        List<String> dup = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : byId.entrySet()) {
            Set<String> files = new LinkedHashSet<>(e.getValue());
            if (files.size() > 1) {
                dup.add(e.getKey() + " → " + String.join(" / ", files));
            }
        }
        if (!dup.isEmpty()) {
            out.add(new Finding(Level.ERROR, "probe.mod.duplicate",
                    Lang.get("probe.duplicate.title", dup.size()),
                    Lang.get("probe.duplicate.detail"),
                    Lang.get("probe.duplicate.advice"),
                    dup));
        }
    }

    private static void checkModCount(List<Finding> out, List<ModSource> mods) {
        int n = mods.size();
        if (n >= 400) {
            out.add(new Finding(Level.WARN, "probe.mod.many",
                    Lang.get("probe.many.title", n),
                    Lang.get("probe.many.detail"),
                    Lang.get("probe.many.advice"),
                    List.of()));
        }
    }

    // ---- 输出 ----

    public static List<String> render(Result result, boolean chinese) {
        List<String> lines = new ArrayList<>();
        lines.add(chinese ? "主动诊断 · " + result.summary() : "Health probe · " + result.summary());
        if (result.findings().isEmpty()) {
            lines.add(chinese ? "没有发现需要提醒的问题。" : "Nothing worth flagging.");
            return lines;
        }
        for (Finding f : result.findings()) {
            lines.add("[" + (chinese ? f.level().zh() : f.level().name()) + "] " + f.title());
            if (!f.detail().isBlank()) {
                lines.add("    " + f.detail());
            }
            if (!f.advice().isBlank()) {
                lines.add("    " + f.advice());
            }
            for (String s : f.suspects()) {
                lines.add("    · " + s);
            }
        }
        return lines;
    }

    /** 写一份给人看的报告，返回路径。 */
    public static Path write(Result result, Path dir, boolean chinese) {
        try {
            Files.createDirectories(dir);
            String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(new java.util.Date(result.atMillis()));
            Path file = dir.resolve("oba-health-" + stamp + ".txt");
            Files.write(file, render(result, chinese), StandardCharsets.UTF_8);
            return file;
        } catch (Throwable t) {
            return null;
        }
    }
}
