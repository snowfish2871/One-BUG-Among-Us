// 写 Windows 进程转储。
//
// 这里没有引 JNA，也没有自带 DLL：转储是靠一段 PowerShell 脚本调 dbghelp 的
// MiniDumpWriteDump 做的。脚本在第一次用到时写到 OBADump/ 下，之后一直复用，
// 用户也可以自己拿它手动跑一份。
//
// 为什么要走子进程：MiniDumpWriteDump 会把目标进程挂起一会儿，在 JVM 自己的
// 线程里调用等于让 GC 和渲染线程一起停住；放到子进程里，这边只是 waitFor。
package dev.oba.dump;

import dev.oba.core.Oba;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public final class MiniDump {

    // 脚本正文。参数名不用 $Pid，PowerShell 里 $PID 是只读的自动变量
    private static final String SCRIPT = """
            # OBA 进程转储助手 / OBA process dump helper
            # 用法 / usage:
            #   powershell -NoProfile -ExecutionPolicy Bypass -File oba-dump-helper.ps1 -TargetPid 1234 -Out out.dmp -Type 2
            param(
                [Parameter(Mandatory = $true)][int]$TargetPid,
                [Parameter(Mandatory = $true)][string]$Out,
                [int]$Type = 2
            )

            $ErrorActionPreference = 'Stop'

            $native = @"
            using System;
            using System.Runtime.InteropServices;
            public static class ObaDumpNative {
                [DllImport("kernel32.dll", SetLastError = true)]
                public static extern IntPtr OpenProcess(uint access, bool inherit, int pid);
                [DllImport("kernel32.dll", SetLastError = true)]
                public static extern bool CloseHandle(IntPtr handle);
                [DllImport("dbghelp.dll", SetLastError = true, CharSet = CharSet.Unicode)]
                public static extern bool MiniDumpWriteDump(IntPtr process, int pid, IntPtr file,
                    uint type, IntPtr param, IntPtr userStream, IntPtr callback);
            }
            "@

            # Add-Type 失败时别让它把后面的真实错误盖住：单独兜一层，把原因打出来
            try {
                Add-Type -TypeDefinition $native
            } catch {
                Write-Output ("add-type-failed " + $_.Exception.Message)
                exit 4
            }

            # 先按 ALL_ACCESS 试，拿不到（多半是受保护进程）再退回只读权限
            $handle = [ObaDumpNative]::OpenProcess(0x1F0FFF, $false, $TargetPid)
            if ($handle -eq [IntPtr]::Zero) {
                $handle = [ObaDumpNative]::OpenProcess(0x0410, $false, $TargetPid)
            }
            if ($handle -eq [IntPtr]::Zero) {
                $code = [Runtime.InteropServices.Marshal]::GetLastWin32Error()
                Write-Output "open-process-failed $code"
                exit 2
            }

            try {
                $dir = [System.IO.Path]::GetDirectoryName($Out)
                if ($dir -and -not (Test-Path $dir)) {
                    New-Item -ItemType Directory -Path $dir | Out-Null
                }
                $stream = [System.IO.File]::Open($Out, [System.IO.FileMode]::Create,
                    [System.IO.FileAccess]::Write, [System.IO.FileShare]::None)
                try {
                    $ptr = $stream.SafeFileHandle.DangerousGetHandle()
                    $ok = [ObaDumpNative]::MiniDumpWriteDump($handle, $TargetPid, $ptr,
                        [uint32]$Type, [IntPtr]::Zero, [IntPtr]::Zero, [IntPtr]::Zero)
                } finally {
                    $stream.Dispose()
                }
                if (-not $ok) {
                    $code = [Runtime.InteropServices.Marshal]::GetLastWin32Error()
                    Write-Output "write-failed $code"
                    exit 3
                }
                Write-Output ("ok " + (Get-Item $Out).Length)
                exit 0
            } finally {
                if ($null -ne $handle -and $handle -ne [IntPtr]::Zero) {
                    [ObaDumpNative]::CloseHandle($handle) | Out-Null
                }
            }
            """;

    private MiniDump() {
    }

    public static boolean supported() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    // 把脚本落到 OBADump/ 下；已经存在且内容一致就不动它
    //
    // 必须写成 CRLF：Windows PowerShell 5.1 读 LF 换行的 .ps1 时，多行 here-string
    // 的收尾 "@ 认不出来，Add-Type 会拿到一整段被吞进去的脚本，真实错误又被
    // finally 里的 CloseHandle(null) 盖掉 —— 实机上就是这么失败的。
    public static Path helper(Path dir) {
        Path file = dir.resolve(DumpFiles.HELPER_NAME);
        try {
            Files.createDirectories(dir);
            String body = SCRIPT.replace("\r\n", "\n").replace("\n", "\r\n");
            if (!Files.isRegularFile(file) || Files.size(file) != body.getBytes(StandardCharsets.UTF_8).length) {
                Files.writeString(file, body, StandardCharsets.UTF_8);
            }
        } catch (IOException ignored) {
            // 落不下去时后面必然失败，交给调用方报错
        }
        return file;
    }

    // 同步写一份。成功返回路径，失败返回 null 并把原因追加到 log
    public static Path write(Path dir, Path out, DumpLevel level, List<String> log) {
        if (!supported()) {
            log.add("minidump: 只有 Windows 支持进程转储");
            return null;
        }
        Path script = helper(dir);
        if (!Files.isRegularFile(script)) {
            log.add("minidump: 助手脚本写不出来（" + script + "）");
            return null;
        }
        long pid = ProcessHandle.current().pid();
        List<String> cmd = List.of(
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-ExecutionPolicy", "Bypass",
                "-File", script.toAbsolutePath().toString(),
                "-TargetPid", Long.toString(pid),
                "-Out", out.toAbsolutePath().toString(),
                "-Type", Integer.toString(level.minidumpType()));
        ProcessBuilder builder = new ProcessBuilder(cmd);
        builder.redirectErrorStream(true);
        Process process = null;
        try {
            process = builder.start();
            String output;
            try (InputStream in = process.getInputStream()) {
                output = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
            }
            // full 档动辄几分钟，给足时间；超时就把子进程收掉
            boolean done = process.waitFor(10, TimeUnit.MINUTES);
            if (!done) {
                process.destroyForcibly();
                log.add("minidump: 10 分钟没写完，已中止");
                return null;
            }
            if (process.exitValue() != 0) {
                log.add("minidump: 助手返回 " + process.exitValue() + " " + brief(output));
                return null;
            }
            // 助手说成功也再确认一下文件头：MDMP 是 minidump 的magic
            if (!isMinidump(out)) {
                log.add("minidump: 文件写出来了但不是 minidump（" + brief(output) + "）");
                return null;
            }
            log.add("minidump: " + brief(output));
            return out;
        } catch (IOException e) {
            log.add("minidump: 起不来 PowerShell —— " + e.getMessage());
            if (process != null) {
                process.destroyForcibly();
            }
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (process != null) {
                process.destroyForcibly();
            }
            return null;
        }
    }

    private static boolean isMinidump(Path out) {
        if (!Files.isRegularFile(out)) {
            return false;
        }
        try (InputStream in = Files.newInputStream(out)) {
            byte[] head = in.readNBytes(4);
            return head.length == 4 && head[0] == 'M' && head[1] == 'D' && head[2] == 'M' && head[3] == 'P';
        } catch (IOException e) {
            return false;
        }
    }

    // 助手输出可能有好几行（PowerShell 的错误尤其啰嗦），只留开头一段
    private static String brief(String text) {
        if (text == null || text.isBlank()) {
            return "(无输出)";
        }
        String one = text.replace("\r", "").replaceAll("\n+", " | ").trim();
        return one.length() <= 400 ? one : one.substring(0, 400) + "…";
    }

    public static String describe(DumpLevel level) {
        return Oba.ABBR + " minidump " + level.key();
    }
}
