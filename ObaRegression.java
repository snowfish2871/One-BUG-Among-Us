/*
 * OBA 2.2.0Bate 诊断回归检查，JDK 21。将本文件放在仓库根目录，示例命令见审查报告。
 * java -cp "versions/1.21.1-neoforge/build/libs/oba-mc1.21.1-neoforge-2.2.0Bate.jar" ObaRegression.java examples
 * 只读仓库示例。退出测试在独立的临时目录中写入文件，保留结果供核对。
 * FAIL 表示当前版本未达到对应验收条件。存在 FAIL 时进程返回 1。
 */
import dev.oba.core.*;
import dev.oba.loader.*;
import dev.oba.mod.Diagnostics;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public class ObaRegression {
    private static int passed, failed;
    private static final String A = "awesome-machines-2.1.0.jar";
    private static final String B = "coolstuff-1.0.0.jar";
    private static final String FRAME_A = "\tat com.example.awesomemachines.AwesomeMachines.begin(AwesomeMachines.java:5)\n";
    private static final String FRAME_B = "\tat net.mcreator.coolstuff.CoolstuffMod.begin(CoolstuffMod.java:15)\n";
    private static final String CRASH_A = "crash-2026-10-09_18.03.20-client.txt";
    private static final String MANUAL = "crash-2026-10-10_16.47.12-client.txt";

    private static void check(String name, boolean ok, Object actual) {
        if (ok) passed++; else failed++;
        System.out.printf("%-4s  %s    %s%n", ok ? "PASS" : "FAIL", name, actual);
    }
    private static Diagnosis.Report analyze(String text, List<ModSource> mods) {
        var o = new Analyzer.Options();
        o.index = Analyzer.buildIndex(mods);
        o.byModId = ModSource.indexByModId(mods);
        o.detectMcreator = false;
        return Analyzer.analyze(text, o);
    }
    private static String owner(Diagnosis.Report report) {
        var f = report.primarySuspect();
        return f == null ? "未知" : f.fileName();
    }
    private static String summary(Diagnosis.Report report) {
        var f = report.primarySuspect();
        return owner(report) + (f == null ? "" : " " + Diagnosis.Confidence.percent(f.score()) + "%")
                + " / " + report.rootCauseHeadline();
    }
    private static void attribution(List<ModSource> mods, Path crashes) throws Exception {
        String old = "[12:00:00] [worker/ERROR] [main/]: recovered\n"
                + "java.lang.IllegalStateException: recoverable\n" + FRAME_A;
        String fatal = "[12:06:01] [main/FATAL] [main/]: Unrecoverable\n"
                + "java.lang.NullPointerException: actual fault\n" + FRAME_B;
        var one = analyze(fatal, mods);
        var many = analyze(old.repeat(2) + fatal, mods);
        check("对照组，单独的致命事件命中 Cool Stuff", B.equals(owner(one)), summary(one));
        check("重复的旧错误不改变致命事件的首嫌和标题",
                B.equals(owner(many)) && many.rootCauseHeadline().contains("actual fault"), summary(many));

        String outer = "java.lang.IllegalStateException: main error\n" + FRAME_A;
        var main = analyze(outer, mods);
        var suppressed = analyze(outer + "\tSuppressed: java.io.IOException: secondary cleanup\n\t" + FRAME_B, mods);
        check("对照组，主异常命中 Awesome Machines", A.equals(owner(main)), summary(main));
        check("清理资源时的附加异常不替换主异常", A.equals(owner(suppressed)), summary(suppressed));
        var caused = analyze(outer + "Caused by: java.io.IOException: underlying problem\n" + FRAME_B, mods);
        check("根因标题来自主链最内层", caused.rootCauseHeadline().contains("underlying problem"), summary(caused));

        String sodium = "java.lang.IllegalStateException: error\n"
                + "\tat TRANSFORMER/sodium@0.6.5/net.caffeinemc.mods.sodium.SodiumMod.init(SodiumMod.java:10) ~[sodium-0.6.5.jar:?]";
        var reverse = new ArrayList<>(mods);
        Collections.reverse(reverse);
        String forward = owner(analyze(sodium, mods)), backward = owner(analyze(sodium, reverse));
        check("同名类按明确给出的版本和文件定位，调换扫描顺序结果不变",
                "sodium-0.6.5.jar".equals(forward) && forward.equals(backward), forward + " / " + backward);
        var weak = analyze("java.lang.IllegalStateException: unknown\n"
                + "\tat com.example.unrelated.Ghost.run(Ghost.java:3)", mods).primarySuspect();
        check("单独命中 com.example 不应给出高可信度", weak == null || weak.score() < 0.9,
                weak == null ? "未知" : weak.fileName() + " / " + weak.confidence().id());
        var report = analyze(Files.readString(crashes.resolve(CRASH_A)), mods);
        var lines = report.primarySuspect().evidence().stream().filter(e -> e.rule().equals("frame.owner"))
                .map(Diagnosis.Evidence::line).sorted().toList();
        check("证据指向三个栈帧在原文件中的行号", lines.equals(List.of(8, 9, 10)), lines);
    }
    private static void capture(Path dir) throws Exception {
        String logger = Timeline.extractLogger("[12:00:00] [main/ERROR] [com.example.Foo/]: failure");
        check("日志来源字段取 logger 或其包名", logger.equals("com.example") || logger.equals("com.example.Foo"), logger);
        Path log = Files.writeString(dir.resolve("split.log"), "anchor\nCaused by: java.lang.");
        var lines = new LinkedBlockingQueue<String>();
        try (LogWatcher watcher = new LogWatcher(log, e -> lines.add(e.line()), 60).startDaemon("OBA-test")) {
            if (!"anchor".equals(lines.poll(5, TimeUnit.SECONDS))) throw new IllegalStateException("文件监听未就绪");
            // 让第一次轮询读到文件末尾，第二次再写完该行。
            Thread.sleep(350);
            Files.writeString(log, "NullPointerException: test\n", StandardOpenOption.APPEND);
            String line = lines.poll(5, TimeUnit.SECONDS);
            check("跨轮询保留未结束的半行", "Caused by: java.lang.NullPointerException: test".equals(line), line);
        }
    }
    private static void exitReport(List<ModSource> mods, Path crashes, Path dir) throws Exception {
        Path target = Files.createDirectory(dir.resolve("crash-reports"));
        Files.copy(crashes.resolve(CRASH_A), target.resolve(CRASH_A));
        Loader.bind(new LoaderEnv() {
            public String loaderName() { return "regression"; }
            public List<LoadedMod> mods() { return List.of(); }
            public Path gameDir() { return dir; }
            public Object modEventBus() { return null; }
            public void init() {}
            public void onServerStopping(Runnable action) {}
        });
        var d = Diagnostics.get();
        try {
            if (!dir.equals(d.resolveGameDir())) throw new IllegalStateException("拒绝在临时目录以外运行退出测试");
            d.adoptIndex(mods);
            d.rememberExistingCrashReports();
            var old = d.analyzeNewestCrashReport().orElseThrow();
            check("对照组，历史报告确实有首嫌", A.equals(owner(old)), owner(old));
            Files.copy(crashes.resolve(MANUAL), target.resolve(MANUAL));
            d.writeReportOnExit();
            var current = d.lastReport().orElseThrow();
            var disk = Files.readString(dir.resolve("logs").resolve(Oba.LATEST_REPORT));
            check("F3+C 退出后内存与磁盘都指向本次手动崩溃",
                    current.subject().contains(MANUAL) && current.primarySuspect() == null
                            && disk.contains(MANUAL) && !disk.contains(CRASH_A),
                    "内存为本次 " + current.subject().contains(MANUAL) + " / 磁盘为旧报告 " + disk.contains(CRASH_A));
            // 复用空的日志窗口，仅模拟 Appender 在 Diagnostics 边界交付的消息。
            // 另一路通过真正的文件监听读取相同事件，不需要把 Log4j 作为运行依赖。
            String body = "single event\njava.lang.NullPointerException: actual fault\n" + FRAME_B.stripTrailing();
            var single = analyze(body, mods);
            d.onLogLine(body, true, false);
            Path latest = Files.createDirectories(dir.resolve("logs")).resolve("latest.log");
            Files.writeString(latest, "[12:00:00] [main/ERROR] [test.log/]: " + body + "\n");
            d.startTailing();
            Thread.sleep(1200);
            var both = d.analyzeWindow();
            check("一个事件同时经内存和文件采集，命中帧数和得分均保持不变",
                    both != null && B.equals(owner(both)) && both.attributedFrameCount() == 1
                            && Math.abs(both.primarySuspect().score() - single.primarySuspect().score()) < 0.0001,
                    summary(single) + " → " + (both == null ? "未生成报告" : summary(both)));
        } finally {
            d.shutdown();
        }
    }
    public static void main(String[] args) throws Exception {
        Path examples = Path.of(args.length == 0 ? "examples" : args[0]).toAbsolutePath().normalize();
        Path crashes = examples.resolve("crash-reports");
        if (!Files.isDirectory(examples.resolve("mods")) || !Files.isRegularFile(crashes.resolve(CRASH_A))
                || !Files.isRegularFile(crashes.resolve(MANUAL))) {
            throw new IllegalArgumentException("请指定 OBA 2.2.0Bate 仓库的 examples 目录");
        }
        var mods = Analyzer.loadMods(List.of(examples.resolve("mods")));
        var files = mods.stream().map(ModSource::fileName).toList();
        if (!files.containsAll(List.of(A, B, "sodium-0.5.8-old.jar", "sodium-0.6.5.jar"))) {
            throw new IllegalArgumentException("缺少用于回归的示例模组");
        }
        Path dir = Files.createTempDirectory("oba-regression-").toAbsolutePath();
        System.out.println("OBA " + Oba.VERSION + "    临时目录 " + dir);
        attribution(mods, crashes);
        capture(dir);
        exitReport(mods, crashes, dir);
        System.out.printf("%n通过 %d 项，未达到验收条件 %d 项。%n", passed, failed);
        if (failed != 0) System.exit(1);
    }
}
