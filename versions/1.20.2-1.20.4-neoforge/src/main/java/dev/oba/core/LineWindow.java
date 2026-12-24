// 诊断用的日志窗口。
//
// 以前就是一个定长环形缓冲：400 行，谁先来谁占位。问题在于普通 INFO 也会占位：
// 模组刷两屏启动信息，前面那条真错误就被挤出去了，于是分析时说什么都找不到。
// 现在普通行照旧滚动，但「要紧的行」（错误、致命、异常栈帧）不会被普通行挤掉，
// 它们有自己更长的保留额度；真的塞满了才从最旧的开始丢。
package dev.oba.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class LineWindow {

    private static final class Entry {
        final String line;
        final boolean important;

        Entry(String line, boolean important) {
            this.line = line;
            this.important = important;
        }
    }

    private final int capacity;
    private final int importantCapacity;
    private final ArrayDeque<Entry> entries = new ArrayDeque<>();
    private int importantCount;

    public LineWindow(int capacity, int importantCapacity) {
        this.capacity = Math.max(1, capacity);
        this.importantCapacity = Math.max(this.capacity, importantCapacity);
        // 预热 Entry 类。第一次 add 是在日志线程的 synchronized 方法里做的，
        // 如果那时才加载这个类，会去等 mixin 变换器的锁，而拿着变换器的线程
        // 正在打日志、等着这个窗口的锁 → 死锁（26.2 实机 thread dump 证实）
        entries.addLast(new Entry("", false));
        entries.pollFirst();
    }

    public synchronized void add(String line) {
        add(line, false);
    }

    // important 为真表示这行不能随普通信息滚掉。
    // 淘汰总是从最旧的普通行下手；普通行都淘汰完了才动要紧的行。
    public synchronized void add(String line, boolean important) {
        if (line == null) {
            return;
        }
        entries.addLast(new Entry(line, important));
        if (important) {
            importantCount++;
        }
        while (entries.size() > capacity) {
            Entry victim = null;
            Iterator<Entry> it = entries.iterator();
            while (it.hasNext()) {
                Entry e = it.next();
                if (!e.important) {
                    victim = e;
                    it.remove();
                    break;
                }
            }
            if (victim == null) {
                victim = entries.pollFirst();
            }
            if (victim != null && victim.important) {
                importantCount--;
            }
        }
        // 全是重要行的时候，上面的循环不会退出（容量够），这里另外给重要行封顶，
        // 否则一个坏掉的模组每秒刷十条错误，内存就跟着涨了
        while (importantCount > importantCapacity && !entries.isEmpty()) {
            Entry e = entries.pollFirst();
            if (e.important) {
                importantCount--;
            }
        }
    }

    // 按写入顺序取出当前内容
    public synchronized List<String> snapshot() {
        List<String> out = new ArrayList<>(entries.size());
        for (Entry e : entries) {
            out.add(e.line);
        }
        return out;
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized void clear() {
        entries.clear();
        importantCount = 0;
    }
}
