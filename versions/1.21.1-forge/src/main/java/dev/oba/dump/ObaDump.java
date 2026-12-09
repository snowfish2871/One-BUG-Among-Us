// 内存转储的门面：决定什么时候写、写到哪、写完留什么说明。
//
// 三条触发路径共用这里：
//   1) JVM 参数 -Doba.dump=auto|always|off（always 表示装好就先来一份）
//   2) 引擎自己判断：捕获到致命错误、或者怀疑堆在泄漏
//   3) 代码里直接调 ObaDump.capture("原因")，或游戏内 /oba dump
//
// 一段话声明，也会原样写进每份转储的说明文件：
//   转储是只读的：OBA 通过 dbghelp 让系统把进程内存复制成文件，不写回、
//   不修改变量、不改对象、不动堆；所有文件都留在本机的 OBADump 目录，
//   不发往任何地方，也不联网。
package dev.oba.dump;

import dev.oba.core.Diagnosis;
import dev.oba.core.Lang;
import dev.oba.core.ModSource;
import dev.oba.core.Oba;
import dev.oba.mod.Diagnostics;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class ObaDump {

    // 一次只允许写一份：崩溃时可能有多个线程同时想转储，
    // 而 full 档一写就是几百兆，排队比并发安全
    private static final AtomicBoolean BUSY = new AtomicBoolean(false);

    private static volatile Diagnostics diagnostics;
    /** 单个转储超过这个体积就明确提醒一次：1 GB 的 dmp 已经不好拷、不好发。
     *  阈值本身可以用 -Doba.dump.largeMB=… 调，方便自测这条提示。 */
    public static final long LARGE_DUMP_BYTES = 1000L * 1024L * 1024L;

    static long largeLimit() {
        Long mb = Long.getLong("oba.dump.largeMB");
        return mb == null || mb <= 0 ? LARGE_DUMP_BYTES : mb * 1024L * 1024L;
    }

    private static volatile Consumer<String> output = line -> {
    };
    private static volatile DumpConfig config = new DumpConfig();
    private static volatile Path directory;
    private static volatile boolean installed;
    private static volatile boolean started;
    // 这一场已经因为崩溃转过一次了，后面同类触发不再重复
    private static volatile boolean crashCaptured;
    private static volatile boolean leakCaptured;
    private static final ScheduledExecutorService SCHEDULER =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "oba-dump");
                t.setDaemon(true);
                return t;
            });

    private ObaDump() {
    }

    // ---------------------------------------------------------------- 安装

    public static void setOutput(Consumer<String> sink) {
        if (sink != null) {
            output = sink;
        }
    }

    // 由 ObaLifecycle 在构造函数阶段调用。这里不做任何有风险的事：
    // 目录建不出来、配置读不了，都只是把功能关掉
    public static synchronized void install(Diagnostics diag) {
        if (installed) {
            return;
        }
        installed = true;
        diagnostics = diag;
        try {
            Path gameDir = diag.resolveGameDir();
            Path dir = gameDir.resolve(DumpFiles.DIRECTORY_NAME);
            directory = dir;
            config.setDirectory(dir);
            boolean chinese = Lang.isChinese();
            config.load(chinese);
            MiniDump.helper(dir);
            DumpTriggers.start(diag);
            started = true;
            if (config.enabled()) {
                output.accept(Oba.LOG_PREFIX + Lang.get("dump.ready",
                        dir.toString(), config.level().label(chinese), config.format().key()));
            }
            // JVM 参数：always 表示"装好就先来一份"，
            // 用于复现卡死或内存增长时不必等崩溃就能拿到现场
            String mode = System.getProperty("oba.dump", "auto").toLowerCase(Locale.ROOT);
            if ("always".equals(mode) || "now".equals(mode) || "startup".equals(mode)) {
                SCHEDULER.schedule(() -> capture("startup"), 20, TimeUnit.SECONDS);
            }
            if ("off".equals(mode) || "false".equals(mode) || "0".equals(mode) || "none".equals(mode)) {
                output.accept(Oba.LOG_PREFIX + Lang.get("dump.disabledByProperty"));
            }
        } catch (Throwable t) {
            output.accept(Oba.LOG_PREFIX + Lang.get("dump.installFailed", String.valueOf(t)));
        }
    }

    public static boolean installed() {
        return installed;
    }

    public static DumpConfig config() {
        return config;
    }

    // 转储目录。装不上时是 null，调用方显示"未启用"就行
    public static Path directory() {
        return directory;
    }

    // ---------------------------------------------------------------- 触发

    // 捕获到致命错误 / 新的崩溃报告时调这里
    public static void onCrash(Diagnosis.Report report) {
        if (!started || crashCaptured) {
            return;
        }
        if (!enabledByProperty() || !config.enabled() || !config.onCrash()) {
            return;
        }
        crashCaptured = true;
        captureAsync("crash");
    }

    // 堆看着像在泄漏时调这里（判定逻辑在 DumpTriggers）
    public static void onSuspectedLeak(String detail) {
        if (!started || leakCaptured) {
            return;
        }
        if (!enabledByProperty() || !config.enabled() || !config.onGcLeak()) {
            return;
        }
        leakCaptured = true;
        captureAsync("leak-" + detail);
    }

    // ---------------------------------------------------------------- 入口

    // 代码里可直接调用的入口。返回说明文件（或转储文件）的路径，
    // 没有写成功就返回 null
    public static Path capture(String reason) {
        if (!enabledByProperty()) {
            return null;
        }
        if (!config.enabled()) {
            output.accept(Oba.LOG_PREFIX + Lang.get("dump.skippedDisabled"));
            return null;
        }
        if (!config.onRequest() && !"crash".equals(reason) && !reason.startsWith("leak")) {
            output.accept(Oba.LOG_PREFIX + Lang.get("dump.skippedRequest"));
            return null;
        }
        if (!BUSY.compareAndSet(false, true)) {
            output.accept(Oba.LOG_PREFIX + Lang.get("dump.skippedBusy"));
            return null;
        }
        boolean chinese = Lang.isChinese();
        List<String> log = new ArrayList<>();
        Path dir = directory;
        try {
            if (dir == null) {
                Diagnostics diag = diagnostics;
                dir = (diag != null ? diag.resolveGameDir() : Path.of(""))
                        .resolve(DumpFiles.DIRECTORY_NAME);
                directory = dir;
            }
            java.nio.file.Files.createDirectories(dir);
            ZonedDateTime now = ZonedDateTime.now();
            String stamp = DumpFiles.stamp(now);
            String safe = DumpFiles.safeReason(reason);
            output.accept(Oba.LOG_PREFIX + Lang.get("dump.start", config.level().label(chinese), safe));
            // 先按堆上限估个体积：full 档要连整块堆一起倒，最容易超过 1 GB
            long estimated = estimateBytes(config);
            if (estimated > largeLimit()) {
                output.accept(Oba.LOG_PREFIX + Lang.get("dump.warn.large", largeLimit() / 1024 / 1024, estimated / 1024 / 1024));
            }

            Path dmp = null;
            Path heap = null;
            if (config.format().writesMinidump()) {
                Path out = DumpFiles.minidump(dir, stamp, safe);
                dmp = MiniDump.write(dir, out, config.level(), log);
            }
            if (config.format().writesHeap() && config.level().wantsHeap()) {
                // 只有 full 档才顺带导堆：game 档本来就是给"别太大"用的
                heap = HeapDump.write(DumpFiles.heap(dir, stamp, safe), log);
            } else if (config.format().writesHeap()) {
                log.add("heap: 当前档位不导堆（只有 full 档会一并导出）");
            }

            Path summary = writeSummary(dir, stamp, safe, now, dmp, heap, log, chinese);
            DumpFiles.rotate(dir, config.keep());

            long bytes = 0;
            for (Path p : new Path[]{dmp, heap}) {
                if (p != null) {
                    try {
                        bytes += java.nio.file.Files.size(p);
                    } catch (Exception ignored) {
                        // 统计不到就算了
                    }
                }
            }
            if (dmp == null && heap == null) {
                output.accept(Oba.LOG_PREFIX + Lang.get("dump.failed", String.join("；", log)));
            } else {
                output.accept(Oba.LOG_PREFIX + Lang.get("dump.done",
                        (dmp != null ? dmp.toString() : heap.toString()), bytes / 1024 / 1024));
                if (bytes > largeLimit()) {
                    // 实际写出来比估算还大，再提醒一次，并说明只留在本机
                    output.accept(Oba.LOG_PREFIX + Lang.get("dump.warn.written", bytes / 1024 / 1024, largeLimit() / 1024 / 1024, String.valueOf(dir)));
                }
            }
            return summary;
        } catch (Throwable t) {
            output.accept(Oba.LOG_PREFIX + Lang.get("dump.failed", String.valueOf(t)));
            return null;
        } finally {
            BUSY.set(false);
        }
    }

    /** 粗估这次会写出多少字节；只是用来提前给一句提醒，不追求准。 */
    private static long estimateBytes(DumpConfig config) {
        long heap = Runtime.getRuntime().maxMemory();
        long bytes = 0;
        if (config.format().writesMinidump()) {
            bytes += switch (config.level()) {
                case THREADS -> 8L * 1024 * 1024;
                case GAME -> Math.max(64L * 1024 * 1024, heap / 4);
                case FULL -> heap + heap / 4;
            };
        }
        if (config.format().writesHeap() && config.level().wantsHeap()) {
            bytes += heap;
        }
        return bytes;
    }

    public static void captureAsync(String reason) {
        SCHEDULER.execute(() -> capture(reason));
    }

    // 命令行走的入口：那边没有 Diagnostics，也没有附属进程，
    // 所以这里自己把目录与配置准备好再调 capture。
    // 命令行给的档位/格式只写到系统属性里，不会改掉 dumpconfig
    public static Path captureFromCli(Path gameDir, String level, String format, String reason) {
        if (level != null && !level.isBlank()) {
            System.setProperty("oba.dump.level", level);
        }
        if (format != null && !format.isBlank()) {
            System.setProperty("oba.dump.format", format);
        }
        try {
            Path dir = gameDir.resolve(DumpFiles.DIRECTORY_NAME);
            directory = dir;
            config.setDirectory(dir);
            config.load(Lang.isChinese());
        } catch (Throwable t) {
            output.accept(Oba.LOG_PREFIX + Lang.get("dump.installFailed", String.valueOf(t)));
            return null;
        }
        return capture(reason);
    }

    // 给 /oba dump 和状态命令用
    public static String status(boolean chinese) {
        if (!installed) {
            return Lang.get("dump.state.notInstalled");
        }
        return config.summary(chinese) + "  " + Lang.get("dump.state.dir", String.valueOf(directory));
    }

    // ---------------------------------------------------------------- 内部

    private static boolean enabledByProperty() {
        String mode = System.getProperty("oba.dump", "auto").toLowerCase(Locale.ROOT);
        return !("off".equals(mode) || "false".equals(mode) || "0".equals(mode) || "none".equals(mode));
    }

    // 说明文件里放的是一份"人能直接读懂"的现场快照，
    // 不含任何内存内容，也不含玩家路径以外的东西
    private static Path writeSummary(Path dir, String stamp, String reason, ZonedDateTime now,
                                     Path dmp, Path heap, List<String> log, boolean chinese) {
        List<String> lines = new ArrayList<>();
        lines.add(Oba.NAME + " (" + Oba.ABBR + ") " + Oba.VERSION + " —— "
                + (chinese ? "内存转储说明" : "memory dump note"));
        lines.add("");
        lines.add((chinese ? "时间：" : "Time: ") + now);
        lines.add((chinese ? "原因：" : "Reason: ") + reason);
        lines.add((chinese ? "档位：" : "Level: ") + config.level().describe(chinese));
        lines.add((chinese ? "格式：" : "Format: ") + config.format().key());
        long pid = ProcessHandle.current().pid();
        lines.add((chinese ? "进程：" : "Process: ") + "pid=" + pid
                + "  jvm=" + System.getProperty("java.version")
                + "  os=" + System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " " + System.getProperty("os.arch"));
        MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
        long used = mem.getHeapMemoryUsage().getUsed() / 1024 / 1024;
        long max = mem.getHeapMemoryUsage().getMax() / 1024 / 1024;
        lines.add((chinese ? "堆：" : "Heap: ") + used + " / " + max + " MB");
        lines.add("");
        lines.add((chinese ? "文件：" : "Files:"));
        lines.add("  minidump: " + (dmp != null ? dmp.getFileName() : "-"));
        lines.add("  heap:     " + (heap != null ? heap.getFileName() : "-"));
        lines.add("");
        if (!log.isEmpty()) {
            lines.add((chinese ? "过程：" : "Steps:"));
            for (String entry : log) {
                lines.add("  " + entry);
            }
            lines.add("");
        }
        Diagnostics diag = diagnostics;
        if (diag != null) {
            List<ModSource> mods = diag.sources();
            lines.add((chinese ? "已索引模组：" : "Indexed mods: ") + mods.size());
            int limit = Math.min(40, mods.size());
            for (int i = 0; i < limit; i++) {
                ModSource s = mods.get(i);
                // 一个 jar 里可能声明好几个 modId，说明文件里只列前两个，
                // 免得一行拉得太长
                List<String> ids = s.modIds();
                String id = ids.isEmpty() ? "?" : String.join(", ", ids.size() > 2 ? ids.subList(0, 2) : ids);
                lines.add("  - " + id + "  " + s.display() + "  "
                        + (s.path() != null ? s.path().getFileName() : "?"));
            }
            if (mods.size() > limit) {
                lines.add("  … " + (mods.size() - limit) + (chinese ? " 个略" : " more"));
            }
            lines.add("");
            Diagnosis.Report report = diag.lastReport().orElse(null);
            if (report != null) {
                lines.add((chinese ? "这一次的结论：" : "Verdict:"));
                String headline = report.rootCauseHeadline();
                if (headline != null && !headline.isBlank()) {
                    lines.add("  " + headline);
                }
                Diagnosis.Finding primary = report.primarySuspect();
                if (primary != null) {
                    lines.add("  → " + primary.display() + "  " + primary.fileName()
                            + "  (" + Math.round(primary.score() * 100) + "%)");
                }
                for (Diagnosis.KnownIssue issue : report.issues()) {
                    lines.add("  [" + issue.severity() + "] " + Lang.get(issue.titleKey(),
                            issue.titleArgs().toArray()));
                }
                lines.add("");
            }
        }
        lines.add("--------------------------------------------------------------");
        lines.add(chinese
                ? "这份转储只写在本机。OBA 不改动进程内存、不改对象、不改堆，"
                + "也不会上传任何文件或数据；转储是否分享、分享给谁，完全由你决定。"
                : "This dump stays on this machine. OBA does not modify process memory, "
                + "objects or the heap, and never uploads any file or data. "
                + "Whether you share the dump, and with whom, is entirely up to you.");
        Path file = DumpFiles.summary(dir, stamp);
        DumpFiles.write(file, lines);
        return file;
    }
}
