// 转储目录里那些固定名字和文件命名规则。
//
// 目录固定是 <游戏目录>/OBADump，配置文件 dumpconfig 就在它根下；
// 每次转储产出三件东西：进程转储 .dmp、Java 堆 .hprof（可选）、
// 以及一份 .txt 说明（时间、原因、配置、模组清单、报告摘要）。
package dev.oba.dump;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class DumpFiles {

    public static final String DIRECTORY_NAME = "OBADump";
    public static final String CONFIG_NAME = "dumpconfig";
    public static final String HELPER_NAME = "oba-dump-helper.ps1";
    public static final String SUMMARY_PREFIX = "oba-dump-";

    private static final DateTimeFormatter STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);

    private DumpFiles() {
    }

    public static String stamp(ZonedDateTime now) {
        return STAMP.format(now);
    }

    // 原因会进文件名，这里把不能出现在文件名里的字符换掉
    public static String safeReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return "manual";
        }
        String cleaned = reason.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\u4e00-\\u9fff]+", "-");
        cleaned = cleaned.replaceAll("^-+|-+$", "");
        return cleaned.isEmpty() ? "manual" : cleaned;
    }

    public static Path minidump(Path dir, String stamp, String reason) {
        return dir.resolve(SUMMARY_PREFIX + stamp + "-" + reason + ".dmp");
    }

    public static Path heap(Path dir, String stamp, String reason) {
        return dir.resolve(SUMMARY_PREFIX + stamp + "-" + reason + ".hprof");
    }

    public static Path summary(Path dir, String stamp) {
        return dir.resolve(SUMMARY_PREFIX + stamp + ".txt");
    }

    // 保留最近 keep 份：一次转储的三件东西共用一个时间戳，按时间戳成组删
    public static void rotate(Path dir, int keep) {
        List<Path> all = new ArrayList<>();
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> {
                        String name = p.getFileName().toString();
                        return name.startsWith(SUMMARY_PREFIX) && !name.endsWith(".txt");
                    })
                    .forEach(all::add);
        } catch (IOException e) {
            return;
        }
        // 时间戳相同的是同一份转储，取不同的时间戳集合
        List<String> stamps = all.stream()
                .map(p -> p.getFileName().toString())
                .filter(n -> n.length() > SUMMARY_PREFIX.length() + 15)
                .map(n -> n.substring(SUMMARY_PREFIX.length(), SUMMARY_PREFIX.length() + 15))
                .distinct()
                .sorted(Comparator.reverseOrder())
                .toList();
        for (int i = Math.max(0, keep); i < stamps.size(); i++) {
            String stamp = stamps.get(i);
            try (Stream<Path> stream = Files.list(dir)) {
                stream.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().contains(stamp))
                        .forEach(p -> {
                            try {
                                Files.deleteIfExists(p);
                            } catch (IOException ignored) {
                                // 删不掉就留着，下次再试
                            }
                        });
            } catch (IOException ignored) {
                // 目录读不了时连着都不删
            }
        }
    }

    public static void append(Path file, String line) {
        try {
            Files.writeString(file, line + System.lineSeparator(), StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // 说明文件写不进去不该影响转储本身
        }
    }

    public static void write(Path file, List<String> lines) {
        try {
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // 同上
        }
    }
}
