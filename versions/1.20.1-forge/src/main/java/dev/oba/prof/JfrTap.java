package dev.oba.prof;

import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import jdk.jfr.Recording;

/**
 * 可选的 JFR 记录。
 *
 * <p>采样器只能告诉我们「哪个模组的帧在栈顶」，说不清「是抢锁还是刷盘」。JDK 自己的 JFR 有
 * {@code jdk.ExecutionSample}、{@code jdk.JavaMonitorEnter}、{@code jdk.ObjectAllocationSample}，
 * 用它当第二条腿最省事：不用额外下载 async-profiler 的本地库，也不用给玩家加 {@code -javaagent}。</p>
 *
 * <p>默认不开——JFR 每 10 毫秒抓一次栈本身有开销，而且文件动辄几十兆。想开就给
 * {@code -Doba.lag.jfr=on}；开着的时候卡顿超过 500 毫秒会自动把最近两分钟的记录存一份到
 * {@code OBADump/jfr-*.jfr}，也可以手动 {@code /oba lag jfr} 存一份。</p>
 *
 * <p>用 {@code jdk.jfr} 的公开 API，没有反射：目标 JDK 17/21/25 都带这个模块，缺了会在加载
 * {@code JfrTap} 时抛 {@code NoClassDefFoundError}，外面统一 catch {@code Throwable} 降级。</p>
 */
public final class JfrTap {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);
    private static final int KEEP = 3;

    private static Recording recording;
    private static Path folder;
    private static String lastError = "";

    private JfrTap() {
    }

    public static boolean wanted() {
        return dev.oba.config.ObaConfig.get().propertyThenBool("oba.lag.jfr", "lag.jfr", false);
    }

    /** 开一份常驻记录，只在内存里滚（{@code setToDisk(false)}），最多留两分钟。 */
    public static synchronized boolean start(Path dir) {
        if (recording != null) {
            return true;
        }
        try {
            Files.createDirectories(dir);
            Recording r = new Recording();
            r.setName("OBA lag");
            r.setMaxAge(Duration.ofSeconds(120));
            r.setToDisk(false);
            // 10 毫秒一次栈采样，和采样器同频，对照着看不会错位
            r.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(10));
            // 抢锁超过 10 毫秒才记，默认是 20 毫秒，卡顿场景里 10 更合用
            r.enable("jdk.JavaMonitorEnter").withThreshold(Duration.ofMillis(10));
            // 分配采样：JFR 默认每秒 150 个样本，够看出热点
            r.enable("jdk.ObjectAllocationSample");
            r.start();
            recording = r;
            folder = dir;
            lastError = "";
            return true;
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            recording = null;
            return false;
        }
    }

    public static synchronized boolean running() {
        return recording != null;
    }

    public static synchronized String lastError() {
        return lastError;
    }

    /** 把当前记录（最近两分钟）落盘一份，返回文件路径；没开记录或失败返回 null。 */
    public static synchronized Path dump(String reason) {
        if (recording == null || folder == null) {
            return null;
        }
        try {
            String stamp = STAMP.format(ZonedDateTime.now());
            String safe = (reason == null || reason.isBlank() ? "stall" : reason)
                    .replaceAll("[^a-zA-Z0-9_-]", "");
            Path out = folder.resolve("jfr-" + stamp + (safe.isEmpty() ? "" : "-" + safe) + ".jfr");
            Files.deleteIfExists(out);
            recording.dump(out);
            rotate(folder);
            return out;
        } catch (Throwable t) {
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
            return null;
        }
    }

    public static synchronized void stop() {
        if (recording != null) {
            try {
                recording.stop();
                recording.close();
            } catch (Throwable ignored) {
                // 停不下来也只能算了，别把游戏退出流程拖住
            }
            recording = null;
        }
    }

    private static void rotate(Path dir) {
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "jfr-*.jfr")) {
            for (Path p : stream) {
                files.add(p);
            }
        } catch (Throwable ignored) {
            return;
        }
        if (files.size() <= KEEP) {
            return;
        }
        files.sort(Comparator.comparing(p -> p.getFileName().toString()));
        for (int i = 0; i < files.size() - KEEP; i++) {
            try {
                Files.deleteIfExists(files.get(i));
            } catch (Throwable ignored) {
                // 删不掉就留着，下一轮再试
            }
        }
    }
}
