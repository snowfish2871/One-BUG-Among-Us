// 内存转储的档位。
//
// 档位决定两件事：Windows 那边写多完整的小型转储，以及要不要顺带导出一份
// Java 堆。默认取 game —— 只把游戏和加载器自己的私有内存、线程栈、句柄带上，
// 体积通常几兆到几十兆；full 才是把整个进程地址空间倒出来，动辄几百兆。
package dev.oba.dump;

import java.util.Locale;

public enum DumpLevel {

    // 线程栈、模块表、句柄、线程信息。几十 KB 到几 MB，看得出谁在等锁、
    // 哪个线程占着 CPU，但看不到对象内容
    THREADS("threads", "只看线程与模块", "threads and modules only",
            Flags.HANDLE_DATA | Flags.THREAD_INFO | Flags.UNLOADED_MODULES),

    // 默认档：在上面那套的基础上，再加数据段、进程/线程数据、以及栈上引用到的内存。
    // 「游戏部分内存」就是这一档 —— 整合包里 200 个模组时通常 20~80 MB
    GAME("game", "游戏部分内存", "game-side memory",
            Flags.DATA_SEGS | Flags.HANDLE_DATA
                    | Flags.PROCESS_THREAD_DATA | Flags.THREAD_INFO
                    | Flags.INDIRECTLY_REFERENCED_MEMORY | Flags.UNLOADED_MODULES),

    // 完整进程内存。WinDbg 的 !dumpheap / !verifyheap 之类才有的看，
    // 同时会导出一份 Java 堆（.hprof），两份加起来常上一 GB
    FULL("full", "完整进程内存", "full process memory",
            Flags.FULL_MEMORY | Flags.FULL_MEMORY_INFO
                    | Flags.HANDLE_DATA | Flags.THREAD_INFO
                    | Flags.UNLOADED_MODULES | Flags.IGNORE_INACCESSIBLE_MEMORY);

    // MINIDUMP_TYPE 的取值。
    //
    // 单独放一个嵌套类里是因为 Java 不许枚举常量引用写在它们后面的静态字段
    // （会报"非法前向引用"）；换个类名限定一下就绕开了这条限制。
    // 数字直接写死，不从 dbghelp 里反射 MINIDUMP_TYPE：这些值在 Windows SDK
    // 里是固定的，反射一个不存在的东西只会多一段会出错的代码
    private static final class Flags {
        static final int DATA_SEGS = 0x00000001;
        static final int FULL_MEMORY = 0x00000002;
        static final int HANDLE_DATA = 0x00000004;
        static final int UNLOADED_MODULES = 0x00000020;
        static final int INDIRECTLY_REFERENCED_MEMORY = 0x00000040;
        static final int PROCESS_THREAD_DATA = 0x00000100;
        static final int FULL_MEMORY_INFO = 0x00000800;
        static final int THREAD_INFO = 0x00001000;
        static final int IGNORE_INACCESSIBLE_MEMORY = 0x00020000;
    }

    private final String key;
    private final String zh;
    private final String en;
    private final int minidumpType;

    DumpLevel(String key, String zh, String en, int minidumpType) {
        this.key = key;
        this.zh = zh;
        this.en = en;
        this.minidumpType = minidumpType;
    }

    public String key() {
        return key;
    }

    public String label(boolean chinese) {
        return chinese ? zh : en;
    }

    public int minidumpType() {
        return minidumpType;
    }

    // 只有完整档才顺带导 Java 堆：其余两档本来就是冲着"体积别太大"设计的
    public boolean wantsHeap() {
        return this == FULL;
    }

    public static DumpLevel parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return GAME;
        }
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.contains("full") || s.equals("3") || s.equals("all")) {
            return FULL;
        }
        if (s.contains("thread") || s.equals("1")) {
            return THREADS;
        }
        return GAME;
    }

    public String describe(boolean chinese) {
        return chinese
                ? zh + "（minidump 类型 0x" + Integer.toHexString(minidumpType) + "）"
                : en + " (minidump type 0x" + Integer.toHexString(minidumpType) + ")";
    }
}
