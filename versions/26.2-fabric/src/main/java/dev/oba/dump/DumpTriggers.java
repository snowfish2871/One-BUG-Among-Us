// 什么情况下自动转储。
//
// 这里刻意不去改 Diagnostics 的代码：那是个已经很忙的类，加钩子容易在
// 崩溃路径上引入新的空指针。改成用一个小线程定期看三个信号：
//   1) 这一场已经捕获到的致命错误条数有没有变多；
//   2) 堆占用比例在每次 GC 之后是不是还在高位，连续几次就当成泄漏；
//   3) 是否有人手动要求（这条不走这里）。
//
// 轮询间隔 2 秒，开销就是读几个 long，对游戏没有可测量的影响。
package dev.oba.dump;

import dev.oba.core.Lang;
import dev.oba.core.Oba;
import dev.oba.mod.Diagnostics;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;

public final class DumpTriggers {

    private static final long INTERVAL_MS = 2000L;
    // 连续几次"回收完还在高位"才判定为疑似泄漏。
    // 只出现一次多半是全量回收没跑完，不能算
    private static final int LEAK_STREAK = 3;

    private static volatile Thread worker;

    private DumpTriggers() {
    }

    public static synchronized void start(Diagnostics diagnostics) {
        if (worker != null) {
            return;
        }
        Thread thread = new Thread(() -> loop(diagnostics), "oba-dump-watch");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        worker = thread;
        thread.start();
    }

    private static void loop(Diagnostics diagnostics) {
        long seenFatals = 0;
        long seenGc = gcCount();
        int streak = 0;
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Thread.sleep(INTERVAL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            try {
                long fatals = diagnostics.capturedFatals();
                if (fatals > seenFatals) {
                    seenFatals = fatals;
                    // 真正触发转储，一次会话只做一次
                    ObaDump.onCrash(diagnostics.lastReport().orElse(null));
                }
                long gc = gcCount();
                if (gc != seenGc) {
                    seenGc = gc;
                    double ratio = heapRatio();
                    if (ratio >= ObaDump.config().leakThreshold()) {
                        streak++;
                        if (streak >= LEAK_STREAK) {
                            streak = 0;
                            ObaDump.onSuspectedLeak(String.format(java.util.Locale.ROOT, "%d-%d",
                                    (int) Math.round(ratio * 100), (int) (heapUsedMb())));
                        }
                    } else {
                        streak = Math.max(0, streak - 1);
                    }
                }
            } catch (Throwable t) {
                // 这条线程不能因为一次异常就死掉，否则后面所有触发都没了。
                // 只往 stderr 写一行，别去动 ObaDump 的输出通道——
                // 那是给玩家看报告用的，不能被这里覆盖
                System.err.println(Oba.LOG_PREFIX + "dump watcher: " + t);
            }
        }
    }

    private static long gcCount() {
        long total = 0;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            long c = bean.getCollectionCount();
            if (c > 0) {
                total += c;
            }
        }
        return total;
    }

    private static double heapRatio() {
        MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
        long used = mem.getHeapMemoryUsage().getUsed();
        long max = mem.getHeapMemoryUsage().getMax();
        if (max <= 0) {
            return 0;
        }
        return (double) used / (double) max;
    }

    private static long heapUsedMb() {
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed() / 1024 / 1024;
    }

    // 状态命令里显示一行"看门狗在不在"
    public static boolean running() {
        return worker != null && worker.isAlive();
    }

    public static String describe() {
        return Lang.isChinese() ? "转储监视已启动" : "dump watcher running";
    }
}
