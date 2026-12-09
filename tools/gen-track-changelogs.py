"""按「这一条轨道」重写每条轨道的 CHANGELOG.md。

版本目录里的更新日志只回答一个问题：**这条轨道自己**改了什么、修了什么、还剩什么问题。
仓库总体的版本说明在根目录 `CHANGELOG.md`；这里不写别的轨道、不写构建全部轨道的流程。

用法：

    python tools/gen-track-changelogs.py
"""
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from track_info import TRACKS, TRACK_CHANGE_ZH  # noqa: E402

R = pathlib.Path(r"D:\dshgowork\moddoctor")
V = R / "versions"

DATE_210 = "2026-11-05"
DATE_120 = "2026-10-31"
DATE_110 = "2026-10-16"
DATE_101 = "2026-10-15"
DATE_100 = "2026-10-14"

STATUS_ZH = {
    (True, True): "已出包，已实机验证",
    (True, False): "已出包，未实机",
    (False, False): "代码就绪，未出包",
}

ENGINE_110 = """- **六条存档 / 地图规则 + 两条服务端规则**：实体 tick 崩溃、方块实体 tick 崩溃、区块生成失败、
  DataVersion 不匹配、实体数据损坏、世界加载被中止共六条；另两条认「服务端加载到只在客户端
  存在的类」，`NoClassDefFoundError` 与 `ClassNotFoundException` 两种写法各一条。文案中英各一份。
- **规则顺序调整**：点名到加载器的规则排到泛泛的类加载错误前面，同一个崩溃不会被更宽的那条先吃掉。
- **去重键换成「一行日志」**：不再是「规则 + 摘录」，同一条崩溃不会在问题清单里刷出多条同源记录。
- **建索引挪出启动路径**：改成后台线程池并行扫 jar，启动不等它；扫完再补算之前挂起的结论。
- **模组目录指纹**：每个 jar 的名字、大小、修改时间都没变就复用上次的索引，不重扫。
- **索引范围兜底**：除了问加载器要模组列表，还会无条件扫一遍 `<游戏目录>/mods/*.jar` 合并去重——
  加载器给的路径不一定都能当普通文件读，只靠它会漏掉大部分模组。
- **分析离开日志线程**：分析只往自己的单线程队列里排，不再占着 log4j 的 appender 线程；
  超过 4096 字符的行截断后再匹配，单次扫描的规则匹配总预算 2 秒。
- **噪声过滤**：库命名空间（`org.jetbrains`、`kotlin`、`com.google` 等）里的类缺失不再报
  「依赖缺失」，模组自己的类缺失照报。
- **刷屏节流**：同一行错误 5 秒内只算一次；同一条结论 5 分钟内只播一次，攒下的次数合并成
  「又出现了 N 次」；报告文件按结论指纹加 3 秒最小间隔。
- **加载器拒收 jar 的单条规则**：`InvalidModFileException` / `Missing required field ... in dependency`
  现在有自己的规则，文案直接说明「这个 jar 比拼的加载器新，一个坏包会让整个 mods 目录都不加载」。
- **平台 jar 不进索引**：加载器本体、Minecraft 自己、启动器和 `libraries/` 下的库不再被当成模组，
  归因不会再把崩溃算到 neoforge 头上（实机上真出现过 99% 可信度指着加载器自己）。
- **报告门槛**：只有警告级、又没点到任何模组的命中不再单独写报告文件，只在对话里播一次。
- **采样器名不再当模组名**：`graphics.sampler_missing` 不再把 `Sampler2` 这类名字当 modId 去查。
- **区块规则认可真实 region 日志**：1.20.1 服务端把区块文件截断后打的是
  `Region file ... has truncated header: 300` 和上百条 `has an invalid sector at index: N`，
  原来的规则一条都不认，现在两句都认。
- **按形状去重 + 时间线折叠**：同一句只差数字的命中（`index: 0`、`index: 1`…）合并成一条结论，
  时间线同一形状只留两行、后面跟一句「重复了 N 次，已折叠」。
- **服务端拦客户端类的那句话也认**：Forge 1.20.1 专用服务端报的是
  `Attempted to load class net/minecraft/client/... for invalid dist DEDICATED_SERVER`，
  不是 `NoClassDefFoundError`，规则两种都认。
- **tick 钩子改反射挂载**：NeoForge 20.2 上 `bus.register` 会拒绝方法签名为 `handle(Event)` 的监听器
  （抽象事件类不能注册），改成 `IEventBus.addListener(Class, Consumer)`；停服监听器拆出同一个
  `try`，tick 挂不上不再连带停服通知一起失效。
- **采集器不再把每条日志都当错误**：`Level.isInRange(ERROR, ALL)` 在 log4j2 里读作「从 ERROR
  一直到 ALL」，而严重度是反着排的，INFO / DEBUG 全被算成错误；一次一百多行、一条 ERROR 都没有
  的启动被报成「捕获到 2284 行错误」。改成 `isMoreSpecificThan(ERROR)`，致命只看 `isMoreSpecificThan(FATAL)`。
- **播报节流记住多条键**：键从「整句异常文本」改成「异常类型（冒号之前）+ 元凶文件 + 首个可定位
  栈帧」，并且记住最近 16 条，交替出现的两种异常不会再把对方的抑制顶掉。
"""

VERIFY_ENGINE = """- 引擎自测 **203 / 203** 通过，运行时验证台 **52 / 52** 通过。"""

ENGINE_120 = """- **崩溃后的附属进程做进同一个 jar**：客户端启动时用 `javaw -cp <本 jar>` 另起一个 JVM，入口
  `dev.oba.companion.CompanionMain`；游戏退出时关闭钩子往 `logs/oba-companion/` 写交接 JSON，
  它读到就开窗。分发物仍然只有一个文件，没有 exe，也不往临时目录解东西。
- **窗口三态**：崩了顶栏写「崩溃」并抢前台；只是捕获过错误写「出过错误」；一条错误都没有的正常
  退出不开窗。判据分别是本场新出现的崩溃报告、交接 JSON 里的 `capturedErrors`、以及两者都没有。
- **问题清单带规则名**：每条下面一行 `规则: <规则名>`，不用再去翻报告正文。
- **`--tab=report|timeline|environment|json`**：打开时直接翻到那一页。
- **毛玻璃外观**：背后一块屏幕截图缩到四分之一、方框模糊，铺半透明着色，外层圆角裁剪，
  加软阴影和 1px 高光边。Windows 没有公开的背景模糊接口，底图靠截屏；挪窗口会重抓，
  抓之前得先把窗口藏起来（逐像素透明与整窗不透明度互斥，早先那版淡入直接把窗口弄没了）。
- **套在别的 jar 里的模组（jar-in-jar）也能读**：这类模组的路径在 zip 文件系统上，
  `Path.toFile()` 会抛 `UnsupportedOperationException`，原来会把 OBA 自己带崩（栈顶在
  `McreatorDetector.probeForBanner`）。现在读 jar 一律走流，路径只在真的是本地文件时才转成
  `File`（`ModFiles.isPlainFile`），外面再补一层兜底；内嵌模组因此能作为独立来源参与索引。
- **附属进程只读**：只读 `logs/oba-companion/` 与 `crash-reports/`，不动 `mods/`、不动存档。"""

ENGINE_210 = """- **操作系统级内存转储**：新增 `dev.oba.dump` 包，用 `dbghelp!MiniDumpWriteDump` 写标准 minidump。
  `threads` / `game` / `full` 三档，`full` 额外导一份 Java 堆 `.hprof`；产物落在游戏目录的 `OBADump/`，
  配置是同目录的 `dumpconfig`。三条触发路径：JVM 参数 `-Doba.dump=always`、引擎自己（捕获到致命错误，
  或连续几次 GC 后堆仍高于阈值）、手动（游戏内 `/oba dump`、命令行 `oba dump`、代码里 `ObaDump.capture`）。
- **只读，不外传**：`MiniDumpWriteDump` 只把内存复制成文件，不写回、不改对象；导堆时 `dumpHeap(path, false)`
  里的 `false` 明确表示不做预先的 Full GC。所有文件留在本机 `OBADump/`，不发网络请求、不上传。
- **自动留档**：`DumpTriggers` 每 2 秒看一次捕获到的致命错误条数与堆占用，一次会话里崩溃与泄漏各最多触发一次；
  泄漏的判据是「连续三次 GC 之后堆占用比仍高于 `leak_threshold`」。
- **实机测出来修掉的**：助手脚本改成按 CRLF 写出（Windows PowerShell 5.1 读 LF 的多行 here-string 会认不出收尾的
  `"@`，`Add-Type` 拿到被吞掉的脚本）；`CloseHandle` 加判空、`Add-Type` 失败单独 `exit 4` 并回一行原因；
  补上漏定义的 `dump.state.on` / `dump.state.off` 文案；`/oba status` 里「游戏目录」「最近定位」两行不再露出字面
  占位符；`MiniDump.write` 会校验产物头是 `MDMP` 并把助手输出压成一行打进日志。- **卡顿归因**：新增 `dev.oba.prof` 包。`ModIndex` 用 `Class.getProtectionDomain().getCodeSource().getLocation()`
  把类对到 jar、再对到模组 id（不按 `ClassLoader` 分，模组大多共用一个），映射按 jar 文件名缓存；`LagProfiler`
  每 10 毫秒看一次服务器线程，`RUNNABLE` 才取栈，从栈顶往下找第一个属于某模组的帧记一票，连续忙碌超过
  100 毫秒才把这一段聚合成「卡了多久、前三名各占多少」。另外每秒读一次 `ThreadMXBean#getThreadAllocatedBytes`，
  涨幅超过 8 MB/秒就记下当时栈顶的模组。入口是 `/oba lag` 与 `oba lag`（短写 `lg`）。
  采样间隔带抖动（避开与 50 毫秒 tick 共振），`-Doba.lag.mode=cpu|wall|both` 两种口径（wall 把抢锁与
  异步等待也算进来），卡顿结束时连前三条调用链一起给；归属分「直接认出 / 按名字猜 / 没认出」三档并单列计数。
- **真实 tick 耗时与火焰图**：适配层加了 tick 开始回调（Forge 1.20.x 与 NeoForge 20.2~20.4 走 `Phase.START`，
  NeoForge 20.5+ 走 `ServerTickEvent$Pre`，Fabric 走 `START_SERVER_TICK`），`TickHook` 多一个 `onTickStart()`、
  `Watchdog` 的工厂改成三参；26.x Forge 的事件类位置没核实到，那两条轨道只挂结束回调、按「间隔减 50 毫秒」估算并
  标 `estimated`。窗口留 600 个 tick 算 p50/p95/p99 与最长一次，超 55 毫秒记慢 tick（最多 20 条）。采样时把命中的
  调用链（最多 8 层）折成 `modid <- modid` 的折叠栈，`/oba lag flame` 写 `<游戏目录>/OBAlag/OBAlag<年月日-时分秒>.md`
  与同名 `.json`（每行深度、起止千分比、样本数、标签），同时弹出附属进程窗口画色块火焰图。

  可选 JFR：`-Doba.lag.jfr=on` 滚动记录两分钟，卡顿超过 500 毫秒自动落盘 `OBADump/jfr-*.jfr`，
  `/oba lag jfr` 手动存。

  没做的是火焰图、`AsyncGetCallTrace`、Mixin 埋点、Java Agent 插桩与真实 tick 耗时，理由写在 README 的同一节里。
"""


def head(name, t):
    st = t.get("status_zh") or STATUS_ZH[(t["built"], t["verified"])]
    toml = t["toml"]
    if name.endswith("-forge"):
        toml = f"{toml}（源文件 `mods-forge.toml`）"
    return f"""# 变更记录

这份文件只记 `versions/{name}/` 这一条轨道自己的历史：这一版改了什么、修了什么、还剩什么。
仓库总体的版本说明在根目录的 `CHANGELOG.md`。

## 这条轨道是什么

| 项目 | 值 |
|---|---|
| Minecraft | {t['mc_zh']} |
| 加载器 | {t['loader_zh']} |
| Java | {t['java']} |
| 编译目标 | {t['target']} |
| 描述文件 | {toml} |
| 产物 | `{t['jar']}` |
| 状态 | {st} |

{t['note_zh']}
"""


def section_210(name, t):
    out = [f"## 2.1.0 — {DATE_210}", ""]
    out += ["### 这一版这条轨道改了什么", ""]
    out += [f"- 版本号改成 `2.1.0`，产物换成 `{t['jar']}`；这一版只加功能，没有回退 1.2.0 的行为。", ""]
    out += ["### 这一版进到这个 jar 里的引擎改动", "", ENGINE_210, ""]
    out += ["### 这一版验证到哪一步", ""]
    out += ["- 这条轨道的 jar 出了包，客户端 10 / 10、服务端 8 / 8 都跑到主菜单或 `Done`，横幅是 `2.1.0`。", ""]
    out += ["- 转储三档都量过（服务端 NeoForge 21.1.262）：threads 约 1 MB，game 约 8 MB，full 在 1 GB 堆上得到 878 MB 的 `.dmp` 加 386 MB 的 `.hprof`；`.dmp` 头是 `MDMP`，`dbghelp` 认。", ""]
    out += ["- 三条触发路径都通：`-Doba.dump=always` 启动后自动写一份，`/oba dump` 手动写一份，堆占用超阈值连续三次后 `DumpTriggers` 自己写一份（`leak-48-153`）。", ""]
    out += ["### 这一版还剩的问题", ""]
    out += ["- 转储只在 Windows 上验过；Linux / macOS 上这条功能不启用，非 HotSpot 的 JVM 也导不出堆。", ""]
    out += ["- `full` 档转储可能几百 MB 到 1 GB 以上，体积和写盘时的卡顿还没有更好的折中办法。", ""]
    return "\n".join(out)


def section_120(name, t):
    out = [f"## 1.2.0 — {DATE_120}", ""]
    out += ["### 这一版这条轨道改了什么", ""]
    out += [f"- 版本号抬到 1.2.0，产物换成 `{t['jar']}`；引擎改动与 1.1.0 的规则、归因没有回退。", ""]
    out += ["### 这一版进到这个 jar 里的引擎改动", "", ENGINE_120, ""]
    out += ["### 这一版验证到哪一步", ""]
    if t["verify_zh"]:
        out += [f"- {line}" for line in t["verify_zh"]]
    else:
        out += ["- 没有出包，所以没有实机结果。"]
    out += [VERIFY_ENGINE, ""]
    out += ["### 这一版还剩的问题", ""]
    out += [f"- {line}" for line in t["issues_zh"]]
    out += [""]
    return "\n".join(out)


def section_110(name, t):
    out = [f"## 1.1.0 — {DATE_110}", ""]
    if t["new_in_110"]:
        out += ["这条轨道在 1.1.0 才出现，所以没有更早的版本记录。", ""]

    out += ["### 这一版这条轨道改了什么", ""]
    out += [f"- {line}" for line in TRACK_CHANGE_ZH.get(name, [])] or []
    out += [""]

    out += ["### 这一版进到这个 jar 里的引擎改动", "", ENGINE_110, ""]

    out += ["### 这一版验证到哪一步", ""]
    if t["verify_zh"]:
        out += [f"- {line}" for line in t["verify_zh"]]
    else:
        out += ["- 没有出包，所以没有实机结果。"]
    out += [VERIFY_ENGINE, ""]

    out += ["### 这一版还剩的问题", ""]
    out += [f"- {line}" for line in t["issues_zh"]]
    out += [""]
    return "\n".join(out)


LEGACY_101 = f"""## 1.0.1 — {DATE_101}

- 游戏内 `/oba` 命令树重新注册（此前被重复注册顶掉，整棵树没挂上）。
- 补 `pack.mcmeta` / `pack.png`，加载器不会再把它当成坏掉的资源包报警。
- 日志跟踪不再自己吃自己：自己的结论行和聊天栏回显被显式排除，报告不会层层嵌套。
- 管道里也能上色：`-Doba.color` / `OBA_COLOR` / `--color` 三个开关真正生效。
- 游戏内界面按像素排版，终端按字符列排版，两边共用同一份视觉元素。
"""

LEGACY_100 = f"""## 1.0.0 — {DATE_100}

- 第一版：日志归一化、规则匹配、堆栈反查、模组打分、事故时间线、报告落盘。
- 这条轨道从第一版就有。
- CLI 子命令 `analyze` / `mods` / `mcreator` / `watch` / `version`，以及游戏内 `/oba` 菜单。
"""


def main():
    for name, t in TRACKS.items():
        parts = [head(name, t), section_210(name, t), section_120(name, t), section_110(name, t)]
        if not t["new_in_110"]:
            parts += [LEGACY_101, LEGACY_100]
        text = "\n".join(parts).rstrip() + "\n"
        (V / name / "CHANGELOG.md").write_text(text, encoding="utf-8", newline="\n")
        print(f"{name}: CHANGELOG.md {len(text)} 字符")
    print("%d 条轨道的 CHANGELOG.md 已重写" % len(TRACKS))


if __name__ == "__main__":
    main()
