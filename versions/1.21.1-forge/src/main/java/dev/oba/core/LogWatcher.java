// 像 tail -f 一样跟着日志文件读；文件被轮转或截断就从头再来一遍。
package dev.oba.core;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class LogWatcher implements AutoCloseable {

    // 读到一行就往外发一个事件，顺便带上这一行的初步判断。
    // offset 是这一行第一字节在文件里的位置（之前一直是 0，回溯不到原文）；
    // partial 表示文件到头时这行还没写完（缺换行），不能当完整证据用
    public record Event(long offset, long lineNumber, String line, Diagnosis.KnownIssue issue,
                        boolean fatalHint, boolean partial) {
        public Event(long offset, long lineNumber, String line, Diagnosis.KnownIssue issue, boolean fatalHint) {
            this(offset, lineNumber, line, issue, fatalHint, false);
        }

        public boolean isIssue() {
            return issue != null;
        }
    }

    private final Path file;
    private final Consumer<Event> sink;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final long pollMillis;
    private Thread thread;
    private long lineNumber;
    // 没拼完的一行要在轮询之间留着。以前每次 readFrom 都新建缓冲区，
    // 第一轮读到 "Caused by: java.lang." 后没见到换行就丢了，offset 却已经
    // 推到了文件末尾；第二轮补上后半截时只剩 "NullPointerException: test"
    private final java.io.ByteArrayOutputStream pending = new java.io.ByteArrayOutputStream();
    // pending 第一个字节在文件里的绝对位置
    private long pendingStart;

    public LogWatcher(Path file, Consumer<Event> sink, long pollMillis) {
        this.file = file.toAbsolutePath().normalize();
        this.sink = sink;
        // 再急也别快过 50ms，不然就是白烧 CPU
        this.pollMillis = Math.max(50, pollMillis);
    }

    // 阻塞式主循环，自己丢到守护线程上跑
    public void runBlocking() {
        running.set(true);
        long offset = 0;
        long inode = -1;
        while (running.get()) {
            try {
                if (!Files.isRegularFile(file)) {
                    Thread.sleep(pollMillis);
                    continue;
                }
                long currentInode = fileKey();
                long size = Files.size(file);
                if (offset > size || (inode != -1 && currentInode != inode)) {
                    // 文件被轮转或截断了，当成新文件重新读
                    offset = 0;
                    lineNumber = 0;
                    // 旧文件留下的半行不能带进新文件
                    pending.reset();
                }
                inode = currentInode;
                if (size > offset) {
                    offset = readFrom(offset);
                } else {
                    Thread.sleep(pollMillis);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                flushPartial();
                return;
            } catch (IOException e) {
                // 文件正被游戏写着，偶发读失败很正常，歇一会儿再试
                try {
                    Thread.sleep(Math.max(250, pollMillis));
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    flushPartial();
                    return;
                }
            }
        }
    }

    // 起一个守护线程把行推给 sink
    public LogWatcher startDaemon(String threadName) {
        thread = new Thread(this::runBlocking, threadName);
        thread.setDaemon(true);
        thread.start();
        return this;
    }

    public boolean isRunning() {
        return running.get();
    }

    public long lastLineNumber() {
        return lineNumber;
    }

    public Path file() {
        return file;
    }

    // 从 offset 往后读，凑齐整行才发出去；返回新的 offset
    private long readFrom(long offset) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            raf.seek(offset);
            long pos = offset;
            long base = offset;
            // 按字节切行、切完整行之后才解码。这样既不会把多字节字符从中间劈开
            //（一块读 16KB，正好切在汉字中间就会出乱码），也能容忍 GBK 日志
            byte[] buf = new byte[16384];
            int n;
            while ((n = raf.read(buf)) > 0) {
                for (int i = 0; i < n; i++) {
                    if (buf[i] == '\n') {
                        emit(decodeLine(pending.toByteArray()), pendingStart, false);
                        pending.reset();
                    } else {
                        if (pending.size() == 0) {
                            pendingStart = base + i;
                        }
                        pending.write(buf[i]);
                    }
                }
                base += n;
                pos += n;
            }
            return pos;
        }
    }

    // 去掉行尾的 \r，再按内容猜编码
    private String decodeLine(byte[] raw) {
        int len = raw.length;
        if (len > 0 && raw[len - 1] == '\r') {
            len--;
        }
        return LogAnalyzer.decode(java.util.Arrays.copyOf(raw, len));
    }

    private void emit(String line, long offset, boolean partial) {
        lineNumber++;
        Diagnosis.KnownIssue issue = null;
        boolean fatalHint = false;
        if (!partial && !line.isBlank()) {
            Optional<Diagnosis.KnownIssue> found = LogAnalyzer.classifyLine(line);
            if (found.isPresent()) {
                issue = found.get();
                fatalHint = issue.severity() == Diagnosis.Severity.FATAL;
            } else if (looksLikeStackTraceStart(line)) {
                // 命不中规则但明显是异常开头，也提醒一下
                fatalHint = true;
            }
        }
        sink.accept(new Event(offset, lineNumber, line, issue, fatalHint, partial));
    }

    // 停下来时还没等到换行的那半行：照样交出去，但标成残缺，别当完整证据
    private void flushPartial() {
        if (pending.size() == 0) {
            return;
        }
        try {
            emit(decodeLine(pending.toByteArray()), pendingStart, true);
        } catch (Throwable ignored) {
            // 尾巴读不出来就算了
        }
        pending.reset();
    }

    // 判断这一行是不是一段堆栈的开头：Caused by: ... 或 java.lang.XxxException: ...
    private static boolean looksLikeStackTraceStart(String line) {
        String t = line.trim();
        if (t.startsWith("Caused by:") || t.startsWith("Suppressed:")) {
            return true;
        }
        if (t.startsWith("java.lang.") || t.startsWith("java.util.")
                || t.startsWith("java.io.") || t.startsWith("net.minecraft.")
                || t.startsWith("net.neoforged.")) {
            return t.contains("Exception") || t.contains("Error") || t.contains("Throwable");
        }
        return false;
    }

    // 文件身份，用来发现"同名文件被换了一个"
    private long fileKey() {
        try {
            Object key = Files.readAttributes(file, java.nio.file.attribute.BasicFileAttributes.class).fileKey();
            return key == null ? 0L : key.hashCode();
        } catch (IOException e) {
            return -1L;
        }
    }

    // 固定长度的行缓冲，用来留住报错前后的上下文
    public static final class RingBuffer {
        private final String[] lines;
        private int index;
        private int size;

        public RingBuffer(int capacity) {
            this.lines = new String[Math.max(1, capacity)];
        }

        public synchronized void add(String line) {
            lines[index] = line;
            index = (index + 1) % lines.length;
            if (size < lines.length) {
                size++;
            }
        }

        // 按写入顺序取出当前内容
        public synchronized List<String> snapshot() {
            List<String> out = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                int at = (index - size + i + lines.length * 2) % lines.length;
                out.add(lines[at]);
            }
            return out;
        }

        public synchronized int size() {
            return size;
        }
    }

    @Override
    public void close() {
        running.set(false);
        if (thread != null) {
            thread.interrupt();
        }
    }
}
