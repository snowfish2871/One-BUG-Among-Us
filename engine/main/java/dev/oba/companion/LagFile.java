// 读 OBAlag 里的 JSON，转成火焰图要用的行。
//
// 复用 Handoff 里那个极简 JSON 解析器（同一个包，包级可见），
// 少写一份解析器，也保证以后交接文件格式变动时两边一起改。
package dev.oba.companion;

import dev.oba.prof.LagExport;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class LagFile {

    private final List<LagExport.Row> rows;
    private final long total;
    private final String summary;

    private LagFile(List<LagExport.Row> rows, long total, String summary) {
        this.rows = rows;
        this.total = total;
        this.summary = summary;
    }

    List<LagExport.Row> rows() {
        return rows;
    }

    long total() {
        return total;
    }

    String summary() {
        return summary;
    }

    static LagFile read(String path) {
        try {
            String text = Files.readString(Path.of(path), StandardCharsets.UTF_8);
            Object root = Handoff.parseJson(text);
            if (!(root instanceof Map<?, ?> map)) {
                return empty("读不出这份文件：" + path);
            }
            Map<?, ?> flame = map.get("flame") instanceof Map<?, ?> f ? f : Map.of();
            long total = number(flame.get("total"));
            List<LagExport.Row> rows = new ArrayList<>();
            if (flame.get("rows") instanceof List<?> list) {
                for (Object o : list) {
                    if (!(o instanceof Map<?, ?> row)) {
                        continue;
                    }
                    Object label = row.get("l");
                    rows.add(new LagExport.Row(
                            (int) number(row.get("d")),
                            number(row.get("o")) / 10.0,
                            number(row.get("w")) / 10.0,
                            number(row.get("c")),
                            label == null ? "" : String.valueOf(label)));
                }
            }
            Map<?, ?> tick = map.get("tick") instanceof Map<?, ?> t ? t : Map.of();
            StringBuilder sb = new StringBuilder();
            sb.append(tick.isEmpty() ? "" :
                    "tick " + number(tick.get("count")) + " 次 · p50 " + number(tick.get("p50"))
                            + " ms · p95 " + number(tick.get("p95")) + " ms · 最长 "
                            + number(tick.get("max")) + " ms · 慢 tick " + number(tick.get("slow")) + " 次");
            if (Boolean.TRUE.equals(tick.get("lastEstimated"))) {
                sb.append(" · 最近一次为估算");
            }
            return new LagFile(rows, total, sb.toString());
        } catch (Exception e) {
            return empty("读不出这份文件：" + e);
        }
    }

    static String readText(String path) {
        try {
            return Files.readString(Path.of(path), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "读不出这份文件：" + e;
        }
    }

    private static LagFile empty(String why) {
        return new LagFile(List.of(), 0L, why);
    }

    private static long number(Object v) {
        if (v instanceof Number n) {
            return n.longValue();
        }
        if (v instanceof String s) {
            try {
                return Math.round(Double.parseDouble(s));
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }
        return 0L;
    }
}
