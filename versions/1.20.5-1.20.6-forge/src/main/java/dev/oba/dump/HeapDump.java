// 导一份 Java 堆。
//
// 进程转储看到的是 JVM 里那堆对象在内存里的样子，但要看"谁在泄漏"还是得靠
// .hprof：MAT / VisualVM / jhat 都能直接打开。这里用 JDK 自带的
// HotSpotDiagnosticMXBean，不额外依赖任何库，也不 fork jmap。
//
// dumpHeap 的第二个参数 live=true 会先做一次 Full GC，那会真的动到堆；
// 这里一律传 false —— OBA 只读，连"为了导出而回收一次"都不做。
package dev.oba.dump;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class HeapDump {

    private HeapDump() {
    }

    public static boolean supported() {
        return hotspot() != null;
    }

    // 只在 HotSpot 上可用；其他 JVM 上返回 null，由调用方记一行说明
    private static com.sun.management.HotSpotDiagnosticMXBean hotspot() {
        try {
            return ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class);
        } catch (Throwable t) {
            return null;
        }
    }

    public static Path write(Path out, List<String> log) {
        com.sun.management.HotSpotDiagnosticMXBean bean = hotspot();
        if (bean == null) {
            log.add("heap: 这个 JVM 没有 HotSpotDiagnosticMXBean，导不了堆");
            return null;
        }
        try {
            Files.createDirectories(out.getParent());
            // 目标文件必须不存在，否则 dumpHeap 会直接抛
            Files.deleteIfExists(out);
            bean.dumpHeap(out.toAbsolutePath().toString(), false);
            log.add("heap: " + Files.size(out) + " 字节");
            return out;
        } catch (IOException e) {
            log.add("heap: 导出失败 —— " + e.getMessage());
            return null;
        } catch (Throwable t) {
            log.add("heap: 导出失败 —— " + t);
            return null;
        }
    }
}
