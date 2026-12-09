package dev.oba.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模组自己的配置文件。
 *
 * <p>位置：{@code <游戏目录>/config/oba/oba.properties}。以前转储的配置在 {@code OBADump/dumpconfig}，
 * 现在统一搬到这里；老文件还在的机器会自动把值读进来，只读一次。
 *
 * <p>写法是 {@code 键=值}，{@code #} 开头的行是注释。读的时候键名不区分大小写，
 * 值两边的空白会去掉；写回去的时候注释会被保留（只补缺失的键）。
 */
public final class ObaConfig {

    public static final String DIRECTORY = "config/oba";
    public static final String FILE_NAME = "oba.properties";

    private static final ObaConfig INSTANCE = new ObaConfig();

    private final Map<String, String> values = new LinkedHashMap<>();
    private Path file;
    private Path gameDir;

    private ObaConfig() {
    }

    public static ObaConfig get() {
        return INSTANCE;
    }

    /** 读一次配置；文件不存在就照着模板写一份。 */
    public synchronized void load(Path gameDir) {
        this.gameDir = gameDir;
        this.file = gameDir.resolve(DIRECTORY).resolve(FILE_NAME);
        values.clear();
        try {
            Files.createDirectories(file.getParent());
            if (Files.isRegularFile(file)) {
                read(file);
            }
            importOldDumpConfig();
            boolean missing = writeMissing(file);
            if (missing) {
                read(file);
            }
        } catch (Throwable t) {
            System.err.println("[OBA] 配置文件读写失败，改用默认值: " + t);
        }
    }

    public synchronized void reload() {
        if (gameDir == null) {
            return;
        }
        load(gameDir);
    }

    public synchronized Path file() {
        return file;
    }

    private void read(Path path) throws IOException {
        for (String raw : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) {
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = line.substring(0, eq).trim().toLowerCase();
            String value = line.substring(eq + 1).trim();
            int hash = value.indexOf(" #");
            if (hash > 0) {
                value = value.substring(0, hash).trim();
            }
            values.put(key, value);
        }
    }

    /** 老版本把转储配置放在 OBADump/dumpconfig，这里把它的值搬过来（不删老文件）。 */
    private void importOldDumpConfig() {
        if (gameDir == null || values.containsKey("dump.level")) {
            return;
        }
        Path old = gameDir.resolve("OBADump").resolve("dumpconfig");
        if (!Files.isRegularFile(old)) {
            return;
        }
        try {
            for (String raw : Files.readAllLines(old, StandardCharsets.UTF_8)) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) {
                    continue;
                }
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = line.substring(0, eq).trim().toLowerCase();
                String value = line.substring(eq + 1).trim();
                int hash = value.indexOf(" #");
                if (hash > 0) {
                    value = value.substring(0, hash).trim();
                }
                switch (key) {
                    case "enabled" -> values.putIfAbsent("dump.enabled", value);
                    case "level", "档位" -> values.putIfAbsent("dump.level", value);
                    case "format", "格式" -> values.putIfAbsent("dump.format", value);
                    case "keep", "保留" -> values.putIfAbsent("dump.keep", value);
                    case "on_crash" -> values.putIfAbsent("dump.on_crash", value);
                    case "on_gc_leak" -> values.putIfAbsent("dump.on_gc_leak", value);
                    case "on_request" -> values.putIfAbsent("dump.on_request", value);
                    case "leak_threshold" -> values.putIfAbsent("dump.leak_threshold", value);
                    default -> {
                    }
                }
            }
        } catch (Throwable t) {
            System.err.println("[OBA] 读取旧的 OBADump/dumpconfig 失败: " + t);
        }
    }

    /** 把模板里还没写进文件的键追加进去（保留用户已有的行与注释）。返回是否写了东西。 */
    private boolean writeMissing(Path path) throws IOException {
        List<String> lines = new ArrayList<>();
        if (Files.isRegularFile(path)) {
            lines.addAll(Files.readAllLines(path, StandardCharsets.UTF_8));
        }
        String existing = String.join("\n", lines).toLowerCase();
        StringBuilder add = new StringBuilder();
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (String[] entry : TEMPLATE) {
            String line = entry[0];
            // 注释行、空行、没写等号的说明行都不是键，跳过就好，
            // 以前没跳过空行，写默认值时会拿 -1 去 substring 直接抛异常
            if (line == null || line.isBlank() || line.startsWith("#") || !line.contains("=")) {
                continue;
            }
            String key = line.substring(0, line.indexOf('=')).trim().toLowerCase();
            if (existing.contains("\n" + key + "=") || existing.startsWith(key + "=")) {
                continue;
            }
            missing.add(line);
            if (!values.containsKey(key)) {
                values.put(key, line.substring(line.indexOf('=') + 1).trim());
            }
        }
        if (missing.isEmpty() && Files.isRegularFile(path)) {
            return false;
        }
        if (lines.isEmpty()) {
            for (String[] entry : TEMPLATE) {
                lines.add(entry[0]);
            }
        } else {
            lines.add("");
            lines.add("# ---- 以下是新版本补上的键，值取默认 ----");
            lines.addAll(missing);
        }
        Files.write(path, lines, StandardCharsets.UTF_8);
        return true;
    }

    // ---- 取值 ----

    public boolean bool(String key, boolean fallback) {
        String v = values.get(key.toLowerCase());
        if (v == null) {
            return fallback;
        }
        v = v.toLowerCase();
        return v.startsWith("true") || v.startsWith("on") || v.startsWith("yes") || v.equals("1") || v.startsWith("是") || v.startsWith("开");
    }

    public int integer(String key, int fallback) {
        String v = values.get(key.toLowerCase());
        if (v == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public double decimal(String key, double fallback) {
        String v = values.get(key.toLowerCase());
        if (v == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(v.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public String text(String key, String fallback) {
        String v = values.get(key.toLowerCase());
        return v == null || v.isEmpty() ? fallback : v;
    }

    /** 系统属性优先于文件，玩家用 -Doba.xxx 临时改的时候不用动文件。 */
    public String propertyThenFile(String property, String key, String fallback) {
        String p = System.getProperty(property);
        if (p != null && !p.isBlank()) {
            return p.trim();
        }
        return text(key, fallback);
    }

    public boolean propertyThenBool(String property, String key, boolean fallback) {
        String p = System.getProperty(property);
        if (p != null && !p.isBlank()) {
            String v = p.trim().toLowerCase();
            return v.startsWith("true") || v.startsWith("on") || v.startsWith("yes") || v.equals("1");
        }
        return bool(key, fallback);
    }

    public int propertyThenInt(String property, String key, int fallback) {
        String p = System.getProperty(property);
        if (p != null && !p.isBlank()) {
            try {
                return Integer.parseInt(p.trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return integer(key, fallback);
    }

    /** 给 /oba config 和 /oba status 用的摘要。 */
    public synchronized String summary(boolean chinese) {
        StringBuilder sb = new StringBuilder();
        if (chinese) {
            sb.append("配置文件 ").append(file == null ? "(未加载)" : file.toString()).append('\n');
            sb.append("日志诊断 ").append(onOff(bool("diag.log", true)));
            sb.append(" · 主动诊断 ").append(onOff(bool("diag.probe", true)));
            sb.append(" · 卡顿归因 ").append(onOff(bool("lag.enabled", true)));
            sb.append(" · 转储 ").append(onOff(bool("dump.enabled", false)));
            sb.append('\n');
            sb.append("弹窗 ").append(text("companion.mode", "auto"));
            sb.append(" · 毛玻璃 ").append(onOff(bool("companion.glass", true)));
            sb.append(" · 规则库 ").append(onOff(bool("rules.enabled", true)));
            sb.append('\n');
            sb.append("有改动想生效：/oba config reload；想换默认值：/oba config write");
        } else {
            sb.append("config ").append(file == null ? "(not loaded)" : file.toString()).append('\n');
            sb.append("log ").append(onOff(bool("diag.log", true)));
            sb.append(" · probe ").append(onOff(bool("diag.probe", true)));
            sb.append(" · lag ").append(onOff(bool("lag.enabled", true)));
            sb.append(" · dump ").append(onOff(bool("dump.enabled", false)));
            sb.append('\n');
            sb.append("companion ").append(text("companion.mode", "auto"));
            sb.append(" · glass ").append(onOff(bool("companion.glass", true)));
            sb.append(" · rules ").append(onOff(bool("rules.enabled", true)));
            sb.append('\n');
            sb.append("/oba config reload to apply, /oba config write to rewrite defaults");
        }
        return sb.toString();
    }

    private static String onOff(boolean value) {
        return value ? "开" : "关";
    }

    /** 第一次运行时写出去的模板；注释就是说明。 */
    private static final String[][] TEMPLATE = {
            {"# One BUG Among Us 配置文件", ""},
            {"#", ""},
            {"# 改动后可以 /oba config reload 让它在不重启游戏的情况下生效；", ""},
            {"# 键名不区分大小写，值里的 # 后面是注释。", ""},
            {"# 命令行里也可以用 -Doba.xxx=yyy 临时覆盖单个键（优先级更高）。", ""},
            {"", ""},
            {"# ---------- 总开关 ----------", ""},
            {"# 整个模组的总开关。关掉以后除了读这个文件，其它什么都不做。", ""},
            {"enabled=true", ""},
            {"", ""},
            {"# ---------- 诊断：日志 ----------", ""},
            {"# 是否读 latest.log、崩溃报告并给结论。关掉就只有主动诊断。", ""},
            {"diag.log=true", ""},
            {"# 只在出现致命错误时才分析（true=更省 CPU，false=警告也看）。", ""},
            {"diag.log.fatalOnly=false", ""},
            {"", ""},
            {"# ---------- 诊断：主动检查（不依赖日志） ----------", ""},
            {"# 启动后做一次自检：JVM 参数、堆、GC、死锁、每个 jar 的访问转换器、hs_err 崩溃文件、重复模组。", ""},
            {"diag.probe=true", ""},
            {"# 进游戏多少秒之后做第一次自检（太早做工具有的还没起来）。", ""},
            {"diag.probe.delay=120", ""},
            {"# 之后每隔多少秒复查一次；0 = 只做一次。", ""},
            {"diag.probe.interval=600", ""},
            {"# 自检里是否扫每个 mods jar 的 META-INF/accesstransformer.cfg（能提前发现 AT 冲突）。", ""},
            {"diag.probe.atFile=true", ""},
            {"# 自检里是否检查线程死锁（需要 ThreadMXBean 支持，HotSpot 都支持）。", ""},
            {"diag.probe.deadlock=true", ""},
            {"", ""},
            {"# ---------- 卡顿归因 ----------", ""},
            {"# 是否开采样器。关掉以后 /oba lag 只能看到已经记下的内容。", ""},
            {"lag.enabled=true", ""},
            {"# cpu = 只数正在跑 CPU 的样本；wall = 抢锁、等异步也算；both = 两种都记。", ""},
            {"lag.mode=cpu", ""},
            {"# 连续忙碌超过多少毫秒才算「卡了一段」（默认 100）。", ""},
            {"lag.stall=100", ""},
            {"# tick 超过多少毫秒记成「慢 tick」（默认 55，比 50 毫秒的标准 tick 稍宽）。", ""},
            {"lag.tick=55", ""},
            {"# 每秒分配超过多少 MB 记一次分配尖峰（默认 8）。", ""},
            {"lag.allocMB=8", ""},
            {"# 是否开一份常驻的 JFR 记录（会多占一点内存和磁盘，卡顿超过 500 毫秒自动落盘）。", ""},
            {"lag.jfr=false", ""},
            {"", ""},
            {"# ---------- 附属进程窗口 ----------", ""},
            {"# auto = 只有崩溃或捕获到错误时才弹；always = 每次退出都弹；off = 从不弹。", ""},
            {"companion.mode=auto", ""},
            {"# 窗口是否用半透明毛玻璃底。false = 不透明（省 GPU、远程桌面/多显示器更稳）。", ""},
            {"companion.glass=true", ""},
            {"# 窗口是否自动关闭（秒）；0 = 不自动关。", ""},
            {"companion.autoclose=0", ""},
            {"", ""},
            {"# ---------- 内存转储 ----------", ""},
            {"# 是否允许写转储。关掉以后 /oba dump 会拒绝执行。", ""},
            {"dump.enabled=false", ""},
            {"# threads = 线程栈（几 MB）；game = 加数据段（几十 MB）；full = 整个地址空间加 Java 堆（几百 MB 到 1 GB）。", ""},
            {"dump.level=game", ""},
            {"# minidump / heap / both：只写 minidump、只导 Java 堆、还是两样都写。", ""},
            {"dump.format=minidump", ""},
            {"# 保留最近几份（同一秒的 dmp/hprof/txt 算一组一起删）。", ""},
            {"dump.keep=5", ""},
            {"# 捕获到致命错误时自动写一份。", ""},
            {"dump.on_crash=true", ""},
            {"# 连续几次 GC 后堆占用仍高于阈值时自动写一份。", ""},
            {"dump.on_gc_leak=true", ""},
            {"# 允许手动触发（/oba dump、命令行 oba dump）。", ""},
            {"dump.on_request=true", ""},
            {"# 上面的「堆占用仍很高」阈值，0.85 = 85%。", ""},
            {"dump.leak_threshold=0.85", ""},
            {"# 预计超过多少 MB 时先在聊天栏提醒一句。", ""},
            {"dump.large_mb=1000", ""},
            {"", ""},
            {"# ---------- 报告 ----------", ""},
            {"# 退出游戏时是否再写一份总结报告。", ""},
            {"report.onExit=true", ""},
            {"# 低于这个级别的问题不进报告文件：warn / error / fatal。", ""},
            {"report.minSeverity=warn", ""},
            {"", ""},
            {"# ---------- 规则库（obalang） ----------", ""},
            {"# 是否加载 config/oba/rules/ 下的 TSV 规则（把日志翻成中文、丢掉噪音）。", ""},
            {"rules.enabled=true", ""},
            {"# 规则目录，相对游戏目录。放 skip.tsv / dict.tsv / rules.tsv / mask.tsv。", ""},
            {"rules.dir=config/oba/rules", ""},
            {"# 归因前先用规则库过一遍：skip 丢噪音行，mask 抹掉路径和数字", ""},
            {"rules.attribution=true", ""},
            {"", ""},
            {"# ---------- 给别的模组用的上报接口 ----------", ""},
            {"# 是否接受别的模组通过 dev.oba.api.ObaApi 报上来的错误。", ""},
            {"api.enabled=true", ""},
            {"# 一次会话最多接受多少条，防止某个模组刷屏。", ""},
            {"api.maxReports=200", ""},
    };
}
