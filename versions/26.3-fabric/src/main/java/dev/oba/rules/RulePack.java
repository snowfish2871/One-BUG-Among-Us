package dev.oba.rules;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * obalang 规则库的读取与套用。
 *
 * <p>规则库本身是另一个仓库（{@code obalang/}）维护的 TSV：跳过、整句词典、正则规则、脱敏。
 * 这里只做「读进来、按约定顺序套一遍」，规则内容一律以那个仓库为准，OBA 不改写。
 *
 * <p>四个文件放在 {@code <游戏目录>/config/oba/rules/}（相对路径可在配置里改）：
 * {@code skip.tsv}、{@code dict.tsv}、{@code rules.tsv}、{@code mask.tsv}。
 * 文件不在就跳过那一层，全部不在时 {@link #loaded()} 为 false。
 *
 * <p>jar 里带着一份同内容的表（{@code resources/obalang/}）。配置目录里缺哪个就铺哪个，
 * 已经存在的一律不动，这样用户改过的规则不会被升级冲掉；规则库更新时也只管新文件。
 */
public final class RulePack {

    /** jar 内置的那份表，名字与磁盘上一致。 */
    private static final String[] BUNDLED = {"skip.tsv", "dict.tsv", "rules.tsv", "mask.tsv"};

    private record Skip(Pattern regex, boolean lineScope, String reason) {
    }

    private record Rule(Pattern regex, String zh, String id) {
    }

    private record Mask(Pattern regex, String replacement) {
    }

    private static final Pattern HEAD = Pattern.compile(
            "^\\[(?<stamp>[^\\]]*?)(?<time>\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?)\\]\\s+"
                    + "\\[(?<thread>[^/\\]]+)/(?<level>[A-Z]+)\\]\\s+\\[(?<logger>[^\\]]*)\\]:\\s?(?<msg>.*)$");

    private final List<Skip> skips = new ArrayList<>();
    private final Map<String, String> dict = new LinkedHashMap<>();
    private final List<Rule> rules = new ArrayList<>();
    private final List<Mask> masks = new ArrayList<>();
    private Path directory;

    public static RulePack load(Path dir) {
        RulePack pack = new RulePack();
        pack.directory = dir;
        if (dir == null || !Files.isDirectory(dir)) {
            return pack;
        }
        seedDefaults(dir);
        pack.readSkip(dir.resolve("skip.tsv"));
        pack.readDict(dir.resolve("dict.tsv"));
        pack.readRules(dir.resolve("rules.tsv"));
        pack.readMask(dir.resolve("mask.tsv"));
        return pack;
    }

    /**
     * 把 jar 里带的规则表铺到 {@code dir}：只写缺的，不覆盖已有的。
     *
     * <p>返回实际写下的文件名，给命令行和日志用来确认「这次装了几份」。
     */
    public static List<String> seedDefaults(Path dir) {
        List<String> written = new ArrayList<>();
        if (dir == null) {
            return written;
        }
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            return written;
        }
        for (String name : BUNDLED) {
            Path target = dir.resolve(name);
            if (Files.exists(target)) {
                continue;
            }
            try (java.io.InputStream in = RulePack.class.getResourceAsStream("/obalang/" + name)) {
                if (in == null) {
                    continue;
                }
                Files.copy(in, target);
                written.add(name);
            } catch (IOException ignored) {
                // 铺不进去就当没有，读取那一层照旧跳过
            }
        }
        return written;
    }

    /** 热替换：把一个已经读好的包的内容搬到当前实例上，避免各处持有旧引用。 */
    public void reload(RulePack fresh) {
        if (fresh == null) {
            return;
        }
        this.directory = fresh.directory;
        this.skips.clear();
        this.skips.addAll(fresh.skips);
        this.dict.clear();
        this.dict.putAll(fresh.dict);
        this.rules.clear();
        this.rules.addAll(fresh.rules);
        this.masks.clear();
        this.masks.addAll(fresh.masks);
    }

    /** 状态摘要；给 /oba rules 和命令行用。 */
    public java.util.List<String> summary(boolean chinese) {
        java.util.List<String> out = new java.util.ArrayList<>();
        out.add((chinese ? "目录  " : "dir    ") + (directory == null ? "-" : directory.toString()));
        out.add((chinese ? "跳过  " : "skip   ") + skips.size());
        out.add((chinese ? "词典  " : "dict   ") + dict.size());
        out.add((chinese ? "规则  " : "rules  ") + rules.size());
        out.add((chinese ? "掩码  " : "mask   ") + masks.size());
        out.add((chinese ? "文件  " : "files  ") + String.join(", ", listFiles()));
        return out;
    }

    // 当前生效的那一份。分析流程不直接持有 RulePack，走这个静态入口取，
    // 这样 CLI、游戏内、附属进程三条路看到的是同一套规则
    private static volatile RulePack ACTIVE;

    public static RulePack active() {
        return ACTIVE;
    }

    public static void active(RulePack pack) {
        ACTIVE = pack;
    }

    /** 这一行按 skip 规则该不该整行丢掉（只认行级作用域的那几条）。 */
    public boolean drops(String raw) {
        if (raw == null || raw.isEmpty()) {
            return false;
        }
        for (Skip s : skips) {
            if (s.lineScope()) {
                try {
                    if (s.regex().matcher(raw).lookingAt()) {
                        return true;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return false;
    }

    /** 只套脱敏，不做翻译。归因前先跑一遍，免得正则被路径和数字带偏。 */
    public String maskOnly(String line) {
        return masks.isEmpty() ? line : mask(line);
    }

    public boolean loaded() {
        return !skips.isEmpty() || !dict.isEmpty() || !rules.isEmpty() || !masks.isEmpty();
    }

    public Path directory() {
        return directory;
    }

    public String summary() {
        return "skip " + skips.size() + " · dict " + dict.size() + " · rules " + rules.size() + " · mask " + masks.size();
    }

    // ---- 读取 ----

    private void readSkip(Path file) {
        for (String[] cols : rows(file, 4)) {
            boolean lineScope = !"msg".equalsIgnoreCase(cols[0]);
            compile(cols[2]).ifPresent(p -> skips.add(new Skip(p, lineScope, cols[3])));
        }
    }

    private void readDict(Path file) {
        for (String[] cols : rows(file, 2)) {
            dict.put(cols[0], cols[1]);
        }
    }

    private void readRules(Path file) {
        for (String[] cols : rows(file, 4)) {
            compile(cols[1]).ifPresent(p -> rules.add(new Rule(p, cols[2], cols[0])));
        }
    }

    private void readMask(Path file) {
        for (String[] cols : rows(file, 3)) {
            compile(cols[1]).ifPresent(p -> masks.add(new Mask(p, cols[2])));
        }
    }

    private static java.util.Optional<Pattern> compile(String regex) {
        try {
            return java.util.Optional.of(Pattern.compile(regex));
        } catch (Throwable t) {
            return java.util.Optional.empty();
        }
    }

    private static List<String[]> rows(Path file, int columns) {
        List<String[]> out = new ArrayList<>();
        if (!Files.isRegularFile(file)) {
            return out;
        }
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] cols = line.split("\t", -1);
                if (cols.length < columns) {
                    continue;
                }
                out.add(cols);
            }
        } catch (IOException ignored) {
        }
        return out;
    }

    // ---- 套用 ----

    /** 按 skip(行) → 头部解析 → skip(消息) → 词典 → 规则 → 脱敏 的顺序处理一行。 */
    public String translateLine(String raw) {
        if (raw == null || raw.isEmpty()) {
            return raw;
        }
        for (Skip s : skips) {
            if (s.lineScope() && s.regex().matcher(raw).lookingAt()) {
                return raw;
            }
        }
        Matcher m = HEAD.matcher(raw);
        if (!m.matches()) {
            return raw;
        }
        String msg = m.group("msg");
        while (msg.endsWith(" ")) {
            msg = msg.substring(0, msg.length() - 1);
        }
        for (Skip s : skips) {
            if (!s.lineScope() && s.regex().matcher(msg).lookingAt()) {
                return raw;
            }
        }
        String zh = dict.get(msg);
        if (zh == null) {
            for (Rule r : rules) {
                Matcher rm = r.regex().matcher(msg);
                if (rm.matches()) {
                    try {
                        zh = rm.replaceAll(r.zh());
                    } catch (Throwable t) {
                        zh = null;
                    }
                    break;
                }
            }
        }
        if (zh == null) {
            return raw;
        }
        String head = raw.substring(0, m.start("msg"));
        return mask(head + zh);
    }

    private String mask(String line) {
        String out = line;
        for (Mask m : masks) {
            try {
                out = m.regex().matcher(out).replaceAll(m.replacement());
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /** 整个文件翻一遍，写到同目录的 {@code <名字>.zh.log}。返回写出的路径。 */
    public Path translateFile(Path log, boolean chinese) throws IOException {
        Charset charset = detect(log);
        List<String> lines = Files.readAllLines(log, charset);
        List<String> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            out.add(translateLine(line));
        }
        String name = log.getFileName().toString();
        Path target = log.resolveSibling(name + ".zh.log");
        Files.write(target, out, StandardCharsets.UTF_8);
        return target;
    }

    /** 日志里带 UTF-8 BOM 的是启动器那份，其余按 GB18030 读（老的日志多是这个）。 */
    public static Charset detect(Path log) {
        try (var in = Files.newInputStream(log)) {
            byte[] head = new byte[3];
            int n = in.read(head);
            if (n == 3 && (head[0] & 0xFF) == 0xEF && (head[1] & 0xFF) == 0xBB && (head[2] & 0xFF) == 0xBF) {
                return StandardCharsets.UTF_8;
            }
        } catch (IOException ignored) {
        }
        return Charset.forName("GB18030");
    }

    /** 把规则目录里的文件列出来，给 /oba rules 用。 */
    public List<String> listFiles() {
        List<String> out = new ArrayList<>();
        if (directory == null || !Files.isDirectory(directory)) {
            return out;
        }
        try (Stream<Path> stream = Files.list(directory)) {
            stream.filter(p -> p.getFileName().toString().endsWith(".tsv"))
                    .sorted()
                    .forEach(p -> out.add(p.getFileName().toString()));
        } catch (IOException ignored) {
        }
        return out;
    }
}
