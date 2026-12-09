package dev.oba.api;

import dev.oba.config.ObaConfig;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 别的模组把「我这里出事了」告诉 OBA 用的登记处。
 *
 * <p>OBA 只能从日志里猜；模组自己知道自己刚干了什么。这个类就是那条反向通道：
 * 谁出的事、什么症状、建议玩家做什么，直接写进来，OBA 会把它们和其它结论放在一起。
 *
 * <p>用法见 {@code docs/mod-api.md}。要点：任何线程都可以调、绝不能抛异常、
 * 一次会话里同一条最多记一次。
 */
public final class ExternalReports {

    public enum Severity {
        NOTE, WARN, ERROR, FATAL;

        public String zh() {
            return switch (this) {
                case NOTE -> "提示";
                case WARN -> "警告";
                case ERROR -> "错误";
                case FATAL -> "致命";
            };
        }
    }

    public record Entry(long atMillis, String modId, String title, String detail, String advice,
                        Severity severity, List<String> suspects) {
        public String key() {
            return modId + "|" + title + "|" + detail;
        }
    }

    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();
    private static final Set<String> SEEN = new LinkedHashSet<>();
    private static volatile Consumer<String> sink = line -> {
    };
    private static volatile boolean warnedFull;

    private ExternalReports() {
    }

    public static void sink(Consumer<String> consumer) {
        if (consumer != null) {
            sink = consumer;
        }
    }

    /** 登记一条；返回是否真的记下了（关了、超上限、重复都会返回 false）。 */
    public static synchronized boolean add(Entry entry) {
        if (entry == null) {
            return false;
        }
        ObaConfig config = ObaConfig.get();
        if (!config.bool("api.enabled", true)) {
            return false;
        }
        if (SEEN.contains(entry.key())) {
            return false;
        }
        int cap = Math.max(1, config.integer("api.maxReports", 200));
        if (ENTRIES.size() >= cap) {
            if (!warnedFull) {
                warnedFull = true;
                sink.accept("[OBA] 别的模组报上来的问题已经到上限（" + cap + " 条），后面的不再记录。");
            }
            return false;
        }
        SEEN.add(entry.key());
        ENTRIES.put(entry.key(), entry);
        return true;
    }

    public static synchronized List<Entry> all() {
        return new ArrayList<>(ENTRIES.values());
    }

    public static synchronized int size() {
        return ENTRIES.size();
    }

    public static synchronized void clear() {
        ENTRIES.clear();
        SEEN.clear();
        warnedFull = false;
    }

    /** 写一份给玩家看的清单；没有内容就返回 null。 */
    public static synchronized Path write(Path dir, boolean chinese) {
        if (ENTRIES.isEmpty() || dir == null) {
            return null;
        }
        try {
            Files.createDirectories(dir);
            String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
            Path file = dir.resolve("oba-modapi-" + stamp + ".txt");
            List<String> lines = new ArrayList<>();
            lines.add(chinese ? "模组自报的问题（OBA 只记录，不动任何文件）" : "Problems reported by mods (recorded only)");
            lines.add("");
            for (Entry e : ENTRIES.values()) {
                lines.add("[" + (chinese ? e.severity().zh() : e.severity().name()) + "] " + e.modId() + " · " + e.title());
                if (!e.detail().isBlank()) {
                    lines.add("    " + e.detail());
                }
                if (!e.advice().isBlank()) {
                    lines.add("    " + (chinese ? "建议：" : "Advice: ") + e.advice());
                }
                for (String s : e.suspects()) {
                    lines.add("    · " + s);
                }
                lines.add("");
            }
            Files.write(file, lines, StandardCharsets.UTF_8);
            return file;
        } catch (Throwable t) {
            return null;
        }
    }
}
