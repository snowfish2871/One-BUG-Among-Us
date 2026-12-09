// 把卡顿归因的结果落盘：一份给人看的 Markdown，一份给机器看的 JSON。
//
// 为什么是这两个格式：Markdown 直接能贴进 issue，JSON 里的火焰图行（depth/offset/width）
// 是窗口自己画的，也不需要别的工具就能读。目录固定是 <游戏目录>/OBAlag，
// 文件名 OBAlag<yyyyMMdd-HHmmss>，秒级时间戳回答「这是哪一次卡顿」。
package dev.oba.prof;

import dev.oba.core.Oba;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 导出卡顿归因结果。写文件这一步只在玩家/命令行主动要求时发生。 */
public final class LagExport {

    /** 输出目录名。 */
    public static final String DIRECTORY = "OBAlag";

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    /** 火焰图的一行：深度、起点与宽度（都是 0~1000 的千分比）、样本数、名字。 */
    public record Row(int depth, double offset, double width, long count, String label) {
    }

    /** 导出结果：两个文件路径 + 已经算好的火焰图行。 */
    public record Result(Path markdown, Path json, List<Row> rows, long total, String stamp) {
    }

    private LagExport() {
    }

    public static Result write(Path gameDir, LagProfiler prof, boolean chinese) throws IOException {
        Path base = gameDir == null ? Path.of(".").toAbsolutePath() : gameDir;
        Path dir = base.resolve(DIRECTORY);
        Files.createDirectories(dir);

        String stamp = STAMP.format(LocalDateTime.now());
        String name = "OBAlag" + stamp;

        Map<String, Long> collapsed = prof.collapsed();
        List<Row> rows = layout(collapsed);
        long total = 0L;
        for (Row r : rows) {
            if (r.depth() == 0) {
                total = r.count();
                break;
            }
        }

        String md = markdown(prof, rows, total, stamp, chinese);
        String json = json(prof, rows, total, stamp);

        Path mdPath = dir.resolve(name + ".md");
        Path jsonPath = dir.resolve(name + ".json");
        Files.writeString(mdPath, md, StandardCharsets.UTF_8);
        Files.writeString(jsonPath, json, StandardCharsets.UTF_8);
        return new Result(mdPath, jsonPath, rows, total, stamp);
    }

    // ── 火焰图布局 ──────────────────────────────────────────────────────────

    /** 把 "modA;modB;modC" 的折叠栈铺成有层级的行，同一层按样本数从大到小。 */
    static List<Row> layout(Map<String, Long> collapsed) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Map.Entry<String, Long> e : collapsed.entrySet()) {
            String[] parts = e.getKey().split(";");
            StringBuilder path = new StringBuilder();
            for (String part : parts) {
                if (part.isEmpty()) {
                    continue;
                }
                if (path.length() > 0) {
                    path.append(';');
                }
                path.append(part);
                counts.merge(path.toString(), e.getValue(), Long::sum);
            }
        }

        long total = 0L;
        for (Long v : counts.values()) {
            total = Math.max(total, v);
        }

        List<Row> rows = new ArrayList<>();

        // 按父节点分组，再逐层铺开：子节点的宽度加起来正好等于父节点的宽度
        Map<String, List<String>> children = new LinkedHashMap<>();
        for (String key : counts.keySet()) {
            int at = key.lastIndexOf(';');
            String parent = at < 0 ? "" : key.substring(0, at);
            children.computeIfAbsent(parent, k -> new ArrayList<>()).add(key);
        }
        for (List<String> list : children.values()) {
            list.sort(Comparator.comparingLong((String k) -> counts.getOrDefault(k, 0L)).reversed());
        }

        place("", 0, 0.0, children, counts, total, rows);
        return rows;
    }

    /** 递归铺行：{@code start} 是父节点给的起点，子节点依次往后排。 */
    private static void place(String key, int depth, double start,
                              Map<String, List<String>> children, Map<String, Long> counts,
                              long total, List<Row> rows) {
        boolean root = key.isEmpty();
        long count = root ? total : counts.getOrDefault(key, 0L);
        double width = total <= 0L ? 0.0 : count * 1000.0 / total;
        String label = root ? "all" : key.substring(key.lastIndexOf(';') + 1);
        rows.add(new Row(depth, start, width, count, label));
        double cursor = start;
        for (String kid : children.getOrDefault(key, List.of())) {
            place(kid, depth + 1, cursor, children, counts, total, rows);
            long kidCount = counts.getOrDefault(kid, 0L);
            cursor += total <= 0L ? 0.0 : kidCount * 1000.0 / total;
        }
    }

    // ── Markdown ────────────────────────────────────────────────────────────

    private static String markdown(LagProfiler prof, List<Row> rows, long total, String stamp,
                                   boolean chinese) {
        long[] p = prof.tickPercentiles();
        StringBuilder sb = new StringBuilder(4096);
        sb.append("# OBAlag ").append(stamp).append('\n').append('\n');
        sb.append("- OBA ").append(Oba.VERSION).append('\n');
        sb.append(chinese ? "- 采样：每 " : "- Sampling: every ").append(prof.intervalMillis())
                .append(chinese ? " ms，模式 " : " ms, mode ").append(prof.mode()).append('\n');
        sb.append(chinese ? "- " : "- ").append(prof.tickSummary(chinese)).append('\n');
        sb.append("- ").append(prof.status(chinese)).append('\n');
        sb.append("- ").append(prof.coverage(chinese)).append('\n').append('\n');

        sb.append(chinese ? "## tick 耗时\n\n" : "## Tick cost\n\n");
        sb.append(chinese ? "| 分位 | 毫秒 |\n|---|---|\n" : "| Quantile | ms |\n|---|---|\n");
        sb.append("| p50 | ").append(p[0]).append(" |\n");
        sb.append("| p95 | ").append(p[1]).append(" |\n");
        sb.append("| p99 | ").append(p[2]).append(" |\n");
        sb.append(chinese ? "| 最长 | " : "| max | ").append(p[3]).append(" |\n\n");

        List<LagProfiler.Tick> slow = prof.slowTicks(10);
        if (!slow.isEmpty()) {
            sb.append(chinese ? "## 慢 tick\n\n" : "## Slow ticks\n\n");
            sb.append(chinese ? "| 时间 | 耗时 | 最可能的模组 |\n|---|---|---|\n"
                    : "| Time | Took | Likely mods |\n|---|---|---|\n");
            for (LagProfiler.Tick t : slow) {
                sb.append("| ").append(time(t.startMillis())).append(" | ")
                        .append(t.durationMillis()).append(t.estimated() ? "(~)" : "").append(" ms | ")
                        .append(mods(t.mods())).append(" |\n");
            }
            sb.append('\n');
        }

        List<LagProfiler.Stall> stalls = prof.recent(10);
        if (!stalls.isEmpty()) {
            sb.append(chinese ? "## 卡顿段\n\n" : "## Stalls\n\n");
            sb.append(chinese ? "| 开始 | 耗时 | 模组占比 |\n|---|---|---|\n"
                    : "| Start | Took | Mods |\n|---|---|---|\n");
            for (LagProfiler.Stall s : stalls) {
                sb.append("| ").append(time(s.startMillis())).append(" | ")
                        .append(s.durationMillis()).append(" ms | ").append(mods(s.mods())).append(" |\n");
            }
            sb.append('\n');
        }

        sb.append(chinese ? "## 火焰图\n\n" : "## Flame graph\n\n");
        sb.append(chinese ? "```text\n" : "```text\n");
        for (Row r : rows) {
            if (r.depth() == 0) {
                continue;
            }
            sb.append("  ".repeat(Math.max(0, r.depth() - 1)))
                    .append(r.label()).append(' ')
                    .append(total <= 0L ? 0L : Math.round(r.count() * 100.0 / total)).append("%\n");
        }
        sb.append("```\n\n");

        sb.append(chinese
                ? "> 说明：样本来自对服务器线程的定时抓栈，相邻样本之间发生的事情看不到；"
                  + "只统计能归属到模组的帧，原版与库里的帧不计入。\n"
                : "> Note: samples come from periodic stack walks of the server thread; anything between"
                  + " two samples is invisible, and only frames attributable to a mod are counted.\n");
        return sb.toString();
    }

    private static String mods(List<Map.Entry<String, Long>> mods) {
        if (mods == null || mods.isEmpty()) {
            return "-";
        }
        long total = 0L;
        for (Map.Entry<String, Long> e : mods) {
            total += e.getValue();
        }
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map.Entry<String, Long> e : mods) {
            if (i++ > 0) {
                sb.append(" / ");
            }
            sb.append(e.getKey()).append(' ')
                    .append(total <= 0L ? 0L : Math.round(e.getValue() * 100.0 / total)).append('%');
        }
        return sb.toString();
    }

    private static String time(long millis) {
        return java.time.Instant.ofEpochMilli(millis)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalTime()
                .withNano(0)
                .toString();
    }

    // ── JSON ─────────────────────────────────────────────────────────────────

    private static String json(LagProfiler prof, List<Row> rows, long total, String stamp) {
        long[] p = prof.tickPercentiles();
        StringBuilder sb = new StringBuilder(8192);
        sb.append('{').append('\n');
        sb.append("  \"tool\": \"OBA\",\n");
        sb.append("  \"version\": \"").append(Oba.VERSION).append("\",\n");
        sb.append("  \"kind\": \"lag\",\n");
        sb.append("  \"stamp\": \"").append(stamp).append("\",\n");
        sb.append("  \"tick\": {\"count\": ").append(prof.tickCount())
                .append(", \"p50\": ").append(p[0])
                .append(", \"p95\": ").append(p[1])
                .append(", \"p99\": ").append(p[2])
                .append(", \"max\": ").append(p[3])
                .append(", \"slow\": ").append(prof.slowTickCountValue())
                .append(", \"threshold\": ").append(prof.slowTickMillis())
                .append(", \"lastEstimated\": ").append(prof.lastTickEstimated())
                .append("},\n");
        sb.append("  \"flame\": {\"total\": ").append(total).append(", \"rows\": [\n");
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            sb.append("    {\"d\": ").append(r.depth())
                    .append(", \"o\": ").append(Math.round(r.offset()))
                    .append(", \"w\": ").append(Math.round(r.width()))
                    .append(", \"c\": ").append(r.count())
                    .append(", \"l\": \"").append(escape(r.label())).append("\"}");
            sb.append(i + 1 == rows.size() ? "\n" : ",\n");
        }
        sb.append("  ]}\n");
        sb.append('}').append('\n');
        return sb.toString();
    }

    private static String escape(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    /** 给提示文案用：把路径缩成相对游戏目录的样子。 */
    public static String pretty(Path gameDir, Path file) {
        if (file == null) {
            return "";
        }
        try {
            Path base = gameDir == null ? Path.of(".").toAbsolutePath() : gameDir;
            return base.relativize(file.toAbsolutePath()).toString();
        } catch (Throwable t) {
            return file.getFileName().toString();
        }
    }

    /** 目录不存在时先建出来，返回目录本身。 */
    public static Path directory(Path gameDir) throws IOException {
        Path base = gameDir == null ? Path.of(".").toAbsolutePath() : gameDir;
        Path dir = base.resolve(DIRECTORY);
        Files.createDirectories(dir);
        return dir;
    }
}
