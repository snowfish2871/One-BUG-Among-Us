// OBADump/dumpconfig 的读取与写入。
//
// 配置文件刻意做成最简单的 key=value：崩溃现场最缺的是时间，用户不该为了
// 打开转储先去学一种格式。读不认识的键、读坏行都只记一条警告然后跳过，
// 不允许因为一行配置把整个转储功能废掉。
package dev.oba.dump;

import dev.oba.core.Lang;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class DumpConfig {

    // 转储类型：只写进程转储、只导 Java 堆、或者两份都要
    public enum Format {
        MINIDUMP("minidump"),
        HEAP("heap"),
        BOTH("both");

        private final String key;

        Format(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }

        public boolean writesMinidump() {
            return this != HEAP;
        }

        public boolean writesHeap() {
            return this != MINIDUMP;
        }

        public static Format parse(String raw) {
            if (raw == null) {
                return BOTH;
            }
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "minidump", "dmp", "windbg", "process" -> MINIDUMP;
                case "heap", "hprof", "java" -> HEAP;
                default -> BOTH;
            };
        }
    }

    // 默认值：开、游戏内存档、两份都写、留三份
    private volatile boolean enabled = true;
    private volatile DumpLevel level = DumpLevel.GAME;
    private volatile Format format = Format.BOTH;
    private volatile int keep = 3;
    private volatile boolean onCrash = true;
    private volatile boolean onGcLeak = true;
    private volatile boolean onRequest = true;
    // 堆占用超过这个比例、且连续几次回收后都还在涨，才算疑似泄漏
    private volatile double leakThreshold = 0.85;

    private Path directory = Path.of("OBADump");

    public boolean enabled() {
        return enabled;
    }

    public DumpLevel level() {
        return level;
    }

    public Format format() {
        return format;
    }

    public int keep() {
        return Math.max(1, Math.min(20, keep));
    }

    public boolean onCrash() {
        return onCrash;
    }

    public boolean onGcLeak() {
        return onGcLeak;
    }

    public boolean onRequest() {
        return onRequest;
    }

    public double leakThreshold() {
        return leakThreshold;
    }

    public Path directory() {
        return directory;
    }

    public void setDirectory(Path dir) {
        this.directory = dir;
    }

    // 配置文件本身
    public Path file() {
        return directory.resolve(DumpFiles.CONFIG_NAME);
    }

    // 读配置。文件不存在就先写一份带注释的默认配置，
    // 这样用户第一次找得到开关在哪
    public synchronized void load(boolean chinese) {
        // 统一配置（config/oba/oba.properties）里已经有这些键：优先用它。
        // 老机器上只有 OBADump/dumpconfig 的，ObaConfig 会在加载时把值搬过去，所以这里只需要读一处。
        dev.oba.config.ObaConfig cfg = dev.oba.config.ObaConfig.get();
        if (cfg.file() != null) {
            enabled = cfg.bool("dump.enabled", enabled);
            level = DumpLevel.parse(cfg.text("dump.level", level.key()));
            format = Format.parse(cfg.text("dump.format", format.key()));
            keep = clamp(cfg.integer("dump.keep", keep), 1, 20);
            onCrash = cfg.bool("dump.on_crash", onCrash);
            onGcLeak = cfg.bool("dump.on_gc_leak", onGcLeak);
            onRequest = cfg.bool("dump.on_request", onRequest);
            leakThreshold = clampDouble(cfg.decimal("dump.leak_threshold", leakThreshold), 0.3, 0.99);
            applyProperties();
            return;
        }
        try {
            Files.createDirectories(directory);
        } catch (IOException ignored) {
            // 目录建不出来时后面的每一步都会再失败一次，这里不吵
        }
        Path file = file();
        if (!Files.isRegularFile(file)) {
            writeDefault(chinese);
            // 第一次跑、还没生成配置文件时，JVM 参数一样要生效
            applyProperties();
            return;
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return;
        }
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) {
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = line.substring(0, eq).trim().toLowerCase(Locale.ROOT);
            String value = line.substring(eq + 1).trim();
            if (value.isEmpty()) {
                continue;
            }
            switch (key) {
                case "enabled", "enable", "on" -> enabled = bool(value, enabled);
                case "level", "tier", "档位" -> level = DumpLevel.parse(value);
                case "format", "type", "格式" -> format = Format.parse(value);
                case "keep", "rotate", "保留" -> keep = clamp(intOf(value, keep), 1, 20);
                case "on_crash", "crash" -> onCrash = bool(value, onCrash);
                case "on_gc_leak", "gc_leak", "leak" -> onGcLeak = bool(value, onGcLeak);
                case "on_request", "manual" -> onRequest = bool(value, onRequest);
                case "leak_threshold", "threshold" -> leakThreshold = clampDouble(doubleOf(value, leakThreshold), 0.3, 0.99);
                default -> {
                    // 不认识的键保留在文件里不动，下次写默认值时也不覆盖它
                }
            }
        }
        applyProperties();
    }

    // JVM 参数优先于文件：排查现场时改命令行比改文件快
    private void applyProperties() {
        String propLevel = System.getProperty("oba.dump.level");
        if (propLevel != null && !propLevel.isBlank()) {
            level = DumpLevel.parse(propLevel);
        }
        String propFormat = System.getProperty("oba.dump.format");
        if (propFormat != null && !propFormat.isBlank()) {
            format = Format.parse(propFormat);
        }
    }

    // 写一份默认配置。注释用当前语言，键名保持中文注释 + 英文键
    public synchronized void writeDefault(boolean chinese) {
        List<String> out = new ArrayList<>();
        out.add("# OBA 内存转储配置 / OBA memory dump settings");
        out.add("# 改完保存即可，下一次触发时生效。删除本文件会重新生成默认值。");
        out.add("# Edit and save; takes effect on the next capture. Delete the file to get defaults back.");
        out.add("");
        out.add("# 是否允许写转储（true / false）");
        out.add("enabled=" + enabled);
        out.add("");
        out.add("# 档位：threads=只看线程与模块  game=游戏部分内存（默认）  full=完整进程内存");
        out.add("# level: threads | game | full");
        out.add("level=" + level.key());
        out.add("");
        out.add("# 写什么：minidump=WinDbg 的进程转储  heap=Java 堆  both=两份都要");
        out.add("# format: minidump | heap | both");
        out.add("format=" + format.key());
        out.add("");
        out.add("# 最多保留几份，超出的按时间删最旧的（1~20）");
        out.add("keep=" + keep);
        out.add("");
        out.add("# 什么时候自动转储");
        out.add("on_crash=" + onCrash + "    # 捕获到致命错误或崩溃报告时");
        out.add("on_gc_leak=" + onGcLeak + "    # 堆占用高且连续回收后还在涨时");
        out.add("on_request=" + onRequest + "    # 允许 /oba dump 手动触发");
        out.add("");
        out.add("# 疑似泄漏的判定线：堆占用比例");
        out.add("leak_threshold=" + String.format(Locale.ROOT, "%.2f", leakThreshold));
        out.add("");
        try {
            Files.createDirectories(directory);
            Files.write(file(), out, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // 写不进去也不影响运行时使用内存里的默认值
        }
    }

    // 给状态命令用的一行摘要
    public String summary(boolean chinese) {
        if (!enabled) {
            return Lang.get("dump.state.off");
        }
        return Lang.get("dump.state.on", level.label(chinese), format.key(), keep);
    }

    private static boolean bool(String value, boolean fallback) {
        String v = value.toLowerCase(Locale.ROOT);
        if (v.startsWith("true") || v.equals("1") || v.startsWith("yes") || v.equals("on") || v.equals("是")) {
            return true;
        }
        if (v.startsWith("false") || v.equals("0") || v.startsWith("no") || v.equals("off") || v.equals("否")) {
            return false;
        }
        return fallback;
    }

    private static int intOf(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double doubleOf(String value, double fallback) {
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double clampDouble(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
