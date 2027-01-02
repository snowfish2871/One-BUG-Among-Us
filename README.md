# One BUG Among Us

**把 Minecraft 那些天书一样的崩溃日志，直接翻译成一句人话。**

装整合包最让人血压飙升的，往往不是游戏又崩了，而是对着几千行 `latest.log` 和满屏 `at ...` 堆栈干瞪眼，翻半天都不知道是哪个模组在搞事。**One BUG Among Us（下面简称 OBA）** 干的就是帮你翻日志的活：它只看游戏日志、崩溃报告和 `mods/` 里的 jar，看完直接给你一句能照着改的结论——大概率是谁惹的祸、有几成把握、下一步该干嘛。



它不装驱动、不乱改别人的配置，也绝不动你任何模组文件。

- **客户端和服务端都能跑**：客户端直接把结论发在聊天栏里，服务端没聊天栏就打在控制台里。
- **一口气覆盖 13 条版本轨道**：从 1.20.1 一直到 26.3，Forge 和 NeoForge 各自出包。
- **一个 jar 全搞定**：游戏内命令、命令行工具、游戏崩了之后的独立弹窗全塞在同一个 jar 里，不用再装别的东西。

<img src="docs/banner.svg" alt="One BUG Among Us" width="420">

[English](README.en.md) | 简体中文

> **先说声只读**：OBA 只写它自己的报告和日志，绝对不会改、挪或者删你的任何模组文件。
>
> **版本提醒**：你现在看到的是 **`2.2.1Bate` 测试版**，该版本与部分日志相关模组冲突（例如 Duplicate Entity UUID Fix）；如果必须共存请使用 `2.1.0`。
>
> **作者声明**：由于此模组有极高的优先级，请不要将其应用于你重要的或者正在运营的服务器或者存档。高优先级给其它组件造成的影响，及其它的任何问题及影响，此模组的贡献者不会承担！使用则代表你同意并接受可能的潜在的不稳定风险。

## 目录

- [怎么用](#怎么用)
- [支持哪些版本](#支持哪些版本)
- [2.1.0 都加了些啥](#210-都加了些啥)
- [2.2.0Bate 都改了些啥](#220bate-都改了些啥)
- [2.2.1Bate 都改了些啥](#221bate-都改了些啥)
- [哪些翻车现场它都能查](#哪些翻车现场它都能查)
- [游戏里怎么操作](#游戏里怎么操作)
- [游戏崩了之后的独立弹窗](#游戏崩了之后的独立弹窗)
- [不开游戏也能跑](#不开游戏也能跑)
- [幕后原理和踩过的坑](#幕后原理和踩过的坑)
- [自带的 52 条排错规则](#自带的-52-条排错规则)
- [跨版本适配和抢启动顺序](#跨版本适配和抢启动顺序)
- [自己跑测试和打包](#自己跑测试和打包)
- [代码都放哪了](#代码都放哪了)
- [目前搞不定的事](#目前搞不定的事)
- [致谢](#致谢)
- [开源协议](#开源协议)

## 怎么用

1. **当模组塞进游戏里**：照着下面的版本表挑对应版本的 jar，直接丢进 `mods/` 就完事了。进游戏敲 `/oba` 就能弹出能直接点着用的聊天栏菜单；万一游戏真崩了，退出来之后它还会自己弹个独立窗口，把排查结果摆你面前。
2. **不开游戏也能拿来查日志**：手头只有别人发来的日志？直接在终端里拿 `java -jar` 跑同一个 jar，照样能分析日志目录、扫 mods 列表或者实时盯梢（具体命令看[不开游戏也能跑](#不开游戏也能跑)）。

OBA 查错的思路其实跟老玩家手动翻日志一模一样：日志进来后，先靠规则认出「这大概是哪类毛病」，再顺着栈帧里的类名、包名倒推回具体哪个模组，最后攒成一句总结加一张问题清单。**它不靠瞎蒙**——每条结论都附带铁证：踩了哪条规则、在日志第几行、哪一帧堆栈、对应哪个 jar，全摊开给你看。

> **安全声明**：此模组包含外部系统交互，JAR 包可以被游戏加载也可以在游戏外部以命令行形式运行并读取并生成指定数据，外部系统交互功能可能会被其他恶意软件利用，请从正规渠道下载 JAR 包。

## 支持哪些版本

| Minecraft | 加载器 | Java | 对应文件 |
|---|---|---|---|
| 1.20.1 | Forge 47 线（基于 47.4.26 构建） | 17 | `oba-mc1.20.1-forge-2.2.1Bate.jar` |
| 1.20.2 / 1.20.3 / 1.20.4 | Forge 49 线（基于 49.2.13 构建） | 17 | `oba-mc1.20.2-1.20.4-forge-2.2.1Bate.jar` |
| 1.20.2 / 1.20.3 / 1.20.4 | NeoForge 20.2 线（基于 20.2.93 构建） | 17 | `oba-mc1.20.2-1.20.4-neoforge-2.2.1Bate.jar` |
| 1.20.6（Forge 跳过了 1.20.5） | Forge 50 线（基于 50.2.14 构建） | 21 | `oba-mc1.20.5-1.20.6-forge-2.2.1Bate.jar` |
| 1.20.5 / 1.20.6 | NeoForge 20.5 线（基于 20.5.21-beta 构建） | 21 | `oba-mc1.20.5-1.20.6-neoforge-2.2.1Bate.jar` |
| 1.21.1 | Forge 52 线（基于 52.1.20 构建） | 21 | `oba-mc1.21.1-forge-2.2.1Bate.jar` |
| 1.21 ~ 1.21.x | NeoForge 21.1 线 | 21 | `oba-mc1.21.1-neoforge-2.2.1Bate.jar` |
| 26.1.2 | Forge 64 线（基于 26.1.2-64.1.6 构建） | 25 | `oba-mc26.1.2-forge-2.2.1Bate.jar` |
| 26.1.2 | NeoForge 26.1.2 线（基于 26.1.2.130 构建） | 25 | `oba-mc26.1.2-neoforge-2.2.1Bate.jar` |
| 26.2 | Forge 26.2 线（基于 26.2-65.1.5 构建） | 25 | `oba-mc26.2-forge-2.2.1Bate.jar` |
| 26.2 | NeoForge 26.2 线（基于 26.2.0.93 构建） | 25 | `oba-mc26.2-neoforge-2.2.1Bate.jar` |
| 26.3 | Forge 66 线（基于 26.3-66.1.9 构建） | 25 | `oba-mc26.3-forge-2.2.1Bate.jar` |
| 26.3 | NeoForge 26.3 线（基于 26.3.0.117 构建） | 25 | `oba-mc26.3-neoforge-2.2.1Bate.jar` |

1.20.1 只有 Forge 版；从 1.20.2 到 26.3 每个版本段都是 Forge 和 NeoForge 各一条（一共 13 条）。同一版本段的两个包底层共用一套引擎代码，只是套了一层各自的加载器适配。

## 2.1.0 都加了些啥

以前的版本主要就是蹲着看报错日志，2.1.0 顺手把配置、主动体检、查卡顿、存内存转储这些实用功能全补上了：

- **一份带全中文注释的配置文件**：第一次启动会自动在 `config/oba/oba.properties` 生成。查卡顿、崩溃弹窗、毛玻璃特效、内存转储、报告开关、规则库、模组 API 想关哪个关哪个，想临时试一下也能在启动参数里加 `-Doba.xxx` 顶掉。
- **主动做体检**：不用非得等游戏炸了才知道出毛病。敲 `/oba probe`（命令行也能跑）能直接把堆内存、GC 回收器、Metaspace、死锁、BLOCKED 线程、每个 jar 的 Access Transformer、`hs_err_pid*` 还有重复的 modId 全拎出来看一遍。进游戏 120 秒后它会自动查一次，往后每 10 分钟复查一回，结果存在 `logs/oba-health-*.txt`。
- **给别的模组留了接口**：其他模组可以把自己抓到的错主动报给 OBA（接口在 `dev.oba.api`，没任何第三方依赖，玩家没装 OBA 时啥也不干、不会报错）。怎么接看 `docs/mod-api.md`。
- **能热更新的规则库**：在 `config/oba/rules/` 里放 TSV 文件就能自己定「哪些日志行当垃圾扔掉」「哪句报错该怎么翻成人话」，改完直接敲 `/oba rules reload` 就生效，不用重启游戏。归因前会先过一遍它：`skip` 直接扔，`mask` 把路径和变动数字抹掉。
- **抓卡顿还能画火焰图**：后台采样存活线程栈，按 tick 算出 p50 / p95 / p99 和最卡的那一下。敲 `/oba lag flame` 直接把折叠栈画进独立窗口，同时存成 `OBAlag/OBAlag<时间>.md|.json`；想看哪个模组在疯狂吃内存，敲 `/oba lag alloc` 按模组排个榜。
- **本地内存转储**：在 `OBADump/` 里生成 WinDbg 能直接打开的 `.dmp` 文件，可选只记线程、只记游戏内存或者全量。崩溃、疑似 GC 泄漏或者手动都能触发——只读内存、纯本地，绝不往外发数据。
- **崩完弹窗更顺眼了**：游戏退掉之后独立进程自动弹报告窗口，默认按 Markdown 排版，底栏直接给了几个按钮，一点就能开报告、游戏日志、OBA 日志和转储文件夹。

## 2.2.1Bate 都改了些啥

这一版只动三处，全是 2.2.0Bate 发出去之后当场撞上的。

- **规则库跟着 jar 走了**。四张 `.tsv`（`skip` / `dict` / `rules` / `mask`）以前只躺在仓库里，jar 里没有，所以改完表、重新出包，用户那边跑的还是老规则。现在四张表打进 jar，第一次启动往 `config/oba/rules/` 铺一份，缺哪张补哪张，已经存在的绝不覆盖——你自己改过的表，升级不会被冲掉。
- **「缺成员」类异常不再指错人**。`NoSuchMethodError`、`NoSuchFieldError`、`NoClassDefFoundError`、`ClassNotFoundException` 这几种，以前按「成员声明在哪个模组身上」归属，指出来的是被调用的那个库。库在调用链上游、栈帧一大把，按帧数投票必然判到它头上，可把它删掉整条依赖链一起坏。现在改看栈帧里第一个够格的调用方，并把「谁提供、谁引用旧版本」写进备注；实在认不出来就直说认不出来。
- **附属窗口不再一卡一卡**。窗口每次重绘都要在软件层反复糊阴影、玻璃底和渐变高光，一帧三十多毫秒。这些底子现在缓存成一张图，重绘只贴一次；顺手去掉了每次唤醒都硬抢到最前面。1080p、150% 缩放下满窗重绘从 36.5 ms 降到 8~10 ms，点按钮、切页签不再拖。

## 2.2.0Bate 都改了些啥

包号从 2.1.0 抬到了 2.2.0Bate，底下的**归因、收日志、启动顺序和命令行**都被狠狠打磨了一圈。下面每一条，基本都是真金白银实机踩出来的坑。

### 找元凶更靠谱了

- **一码归一码，一次只算一件事**：一份长日志里经常先出个小错、后面又彻底崩了，前面早就扛过去的旧错不该替最后这场崩溃背锅。现在会按根异常把日志拆成独立事件（`splitIncidents` / `chooseIncident`），只给主事件打分——栈帧、规则命中、正文点名全都圈在主事件那几行里，根因标题也取主链最里头那句异常。
- **两个模组撞了同名类不再靠蒙**：先对照栈帧里的 `~[xxx.jar]` 提示和 `模块@版本`；实在分不清就老实说「可能是这几个之一」，把嫌疑 jar 全摆进证据里，置信度打个 `0.55` 折，也不给首帧加分。
- **首帧加分只给真命中**：`+0.85` / `+0.35` 的栈顶加分现在只发给「类名精准对上」的帧，光靠包前缀蹭了个边的不准再仗着排在栈顶白嫖高分。
- **行号指到具体那一帧**：证据里记的改成了栈帧自己在日志里的真实行号，不再笼统指着异常表头那一行。
- **Suppressed 单独算**：`Suppressed` 异常自己算自己的，不再和主异常搅在一锅里互相带偏分数。

### 收日志和调度更稳了

- **两边一起盯，不再算双倍分**：log4j2 appender 和文件监听都会看到同一条报错。以前 appender 拿到的是光秃秃的正文，文件那头带着 `[时间] [线程/级别] [logger]` 前缀，字符串压根对不上，同一段堆栈愣是被算了两遍（测试里置信度直接从 55% 虚高到 99%）。现在 appender 吐出来的行也补齐同样前缀，两边拿「去掉前缀的正文」在 8 秒内去重，后来的直接忽略。
- **超长异常链不再被腰斩**：以前 4000 字符的硬上限动不动就把长堆栈拦腰切断，藏在最底下的真凶直接没了。现在上限拉到了 64000 字符，还改成按结构留：主异常最多留 120 帧、每层 cause 60 帧、每个 Suppressed 30 帧，多出来的折成 `... N more`，整条 `Caused by` / `Suppressed` 链条保得完完整整。
- **半截日志不再被吃掉**：文件监听是轮询读的，以前刚好撞上某一行还没写完换行符，就会把半截直接扔了、offset 还推到文件末尾，下一轮读进来只剩后半句。现在半行先待在缓冲里等下一轮拼齐，offset 记在行首字节；遇到日志轮转或清空时再顺手清掉旧半行。
- **关键报错单独留座**：窗口里硬给 ERROR、FATAL 和栈帧留了 2000 行专座，普通 INFO 刷屏刷上天也挤不走它们。
- **这一场和上一场彻底隔离**：启动时按本场时间清掉旧的已知崩溃报告，退出时只看本场新冒出来的报告。就算你按 `F3+C` 手动把游戏搞崩，也不会串场拿上一局的老结论糊弄你。
- **调度和总开关真正对齐**：ERROR 走防抖合并，FATAL 直接插队立刻分析，顺便把还在排队的防抖任务顶掉；临退出前如果窗口里还有没顾得上看的内容，会补跑最后一遍。`diag.log` 现在是真总闸，`diag.log.fatalOnly`、`report.onExit`、`report.minSeverity` 在采集、调度、写盘三个口子上都会认认真真生效。

### 顺手修掉的命令行小毛病

修掉了几处之前挺硌手的地方：`--json` 和 `--md` 以前会报不认识的选项，现在正常了；`--color=never` 接管道不再卡死不退出；`--` 后面的词不再被当成选项乱解析；`Launcher.main` 现在会把 `Cli.run` 的退出码原样交出去，写脚本直接判断 `$LASTEXITCODE` 就行。

## 哪些翻车现场它都能查

平时玩整合包、开服最容易踩的坑，基本都在这张表里了：

| 常见翻车现场 | OBA 会告诉你啥 | 靠什么认出来 |
|---|---|---|
| 忘了装前置模组 | 直接点名缺谁、要哪个版本区间 | 规则 `neoforge.missing_dependency*` |
| 模组版本没对上 | 说清是装旧了还是装新了，顺带给区间 | 规则 `neoforge.dependency_version` / `incompatible_mod` |
| 同一个 modId 装了两份 | 把撞车的两个文件名列出来，直接删旧的就行 | 规则 `fml.duplicate_mod*` |
| 一个坏 jar 连累整个 mods 目录不加载 | 揪出那个坏包，并提醒 1.20.2~1.20.4 需要 `mandatory` 字段 | 规则 `loader.invalid_mod_file` |
| jar 下了一半断了 | 给文件名，让你重新下一次 | 规则 `jar.corrupt` |
| Mixin 注入炸了 | 指出来是哪个 mixin、动了哪个目标类、被谁改坏的 | 规则 `mixin.*` |
| 找不到类 / 方法 / 字段 | 按包名落回具体模组；常见库命名空间默认静默防误报 | 规则 `class.*` + 噪声过滤 |
| 注册表缺项或者撞名重复注册 | 给出注册项名字和牵扯到的模组 | 规则 `registry.*` |
| 数据包 / 资源包写坏了读不进去 | 报包名和第一条解析报错 | 规则 `datapack.*` / `resourcepack.*` |
| 存档里刷出个坏实体 | 给你实体类型、坐标和首行异常，方便清掉 | 规则 `world.ticking_entity` |
| 方块实体炸了（箱子、机器、刷怪笼等） | 报出方块坐标和异常 | 规则 `world.ticking_block_entity` |
| 区块文件坏了（截断、扇区越界） | 点出坏掉的 `.mca`，建议回档或者删那一块 | 规则 `world.chunk` |
| 高版本存档硬塞进低版本 | 明说 DataVersion 对不上，别白费劲换模组了 | 规则 `world.dataversion` |
| 实体 / 容器的 NBT 数据不合法 | 指向那条数据，提醒八成是中途删过模组留下的尾巴 | 规则 `world.entity_data` |
| 进存档直接起不来 | 指向存档挂着的数据包或模组 | 规则 `world.level_load` |
| 显卡驱动太老 / 走了软件渲染 | 直说这是驱动的锅，别冤枉模组 | 规则 `opengl.*` / `graphics.unsupported_driver` |
| 着色器编不过、缺采样器、帧缓冲不全 | 指向图形模组或者你开的光影包 | 规则 `graphics.shader*` / `sampler_missing` / `framebuffer` |
| 两个优化模组打架改同一个方法 | 把掐架的俩模组都点出来 | 规则 `graphics.mixin_conflict` / `family_conflict` |
| 内存爆了（OOM） | 报出当前堆上限，建议把 `-Xmx` 调大点 | 规则 `memory.outofmemory` |
| 服务器假死（tick 半天不动弹） | OBA 自己掐表算 tick 间隔，报出卡死在哪个阶段 | 看门狗 `watchdog.timeout` |
| 服务端误装了仅客户端模组 | 点出报错的类属于谁，让你从服务端里拿走 | 规则 `server.client_class*` |
| Sinytra Connector 跑的 Fabric 模组出错 | 把 intermediary 名反查回去，精准点名那个 Fabric 模组 | 规则 `connector.*` |
| MCreator 生成的模组工作区 | 靠目录和命名特征认出来，给专门的排查建议 | `McreatorDetector` |
| 崩得太早，OBA 自己还没来得及启动 | 当场没法弹窗，下次开机自动去 `crash-reports/` 补读一份 | 退出钩子 + 启动补读 |
| 正常退出了，但玩的过程中报过错 | 独立窗口照样会弹，顶栏写着「出过错误」 | 交接 JSON 里的 `capturedErrors` |
| 崩在原生库或者被任务管理器直接端了 | 关闭钩子跑不起来，自动退回读本场新生成的崩溃报告 | `CrashReporter` |
| 套娃模组（jar 里还套着 jar） | 里头嵌的那个模组单独算一个来源，照样能建索引、单独背锅 | `ModSource` 流式读取 + `ModFiles` 分流 |

> **作者声明**：此模组没有任何歧视 MCreator 及其使用者的意图。

## 游戏里怎么操作

`/oba` 基本就是把命令行搬进了游戏聊天栏。常用的子命令有 `help`、`status`、`report`、`mods`、`mcreator`、`analyze`、`crash`、`info`，加上 2.1.0 新添的 `probe`、`rules reload`、`lag flame`、`lag alloc`，还有两个专门排障用的：`reindex`（清掉缓存重新扫一遍 `mods/`）和 `threads`（把当前的线程栈塞进报告）。凡是能点的地方都绑了 `ClickEvent`，鼠标点一下就跑，懒得打字也能用得很爽。

顺便提个挺烦人的小细节：Minecraft 聊天栏不是等宽字体——空格 4 px、小写字母大概 6 px、汉字 9 px、加粗之后每个字还要多 1 px。把终端里 100 列宽的排版直接往聊天栏塞，折行会烂得没法看。所以发进聊天栏之前，OBA 会先让 `GameUi.lines` 按像素宽度重新排一遍，分隔线也用制表符压成利索的一整条。

## 游戏崩了之后的独立弹窗

有些崩法根本不给游戏留遗言的机会：比如炸在原生库里、加载半路直接熄火，或者被你一气之下从任务管理器强杀了。那时候游戏里的代码一行都跑不动，聊天栏刚刷出来的结论也跟着没了。

OBA 的办法挺朴素：客户端启动时顺手用 `javaw -cp <同一个 jar>` 多起一个轻飘飘的 JVM，入口是 `dev.oba.companion.CompanionMain`。没有单独的 `.exe`，也不用往临时文件夹里解压什么界面文件。这小进程平时啥也不干，就蹲在后台等游戏进程消失，然后读交接文件、弹窗。

| 这一局的情况 | 窗口顶栏写啥 | 弹不弹窗 |
|---|---|---|
| 啥事没有，正常退出 | 正常退出 | 不弹 |
| 玩的时候抓到错，但没崩 | 出过错误 | 弹 |
| 崩了（冒出新崩溃报告，或交接文件标了） | 崩溃 | 弹，而且直接抢到最前面 |
| 崩在 OBA 自己还没构造好之前 | —— | 啥也没有 |

两边靠 `logs/oba-companion/handoff-*.json` 传话，里面装着一句话结论、元凶卡、问题清单（带规则名）、时间线、环境信息和完整报告。窗口左边直接给你看结论、元凶和问题清单，右边切四个页签看完整报告、时间线、环境信息和原始 JSON。

窗口还顺带做了个毛玻璃效果：Windows 没给 Java 留公开的背景模糊接口，所以 OBA 是把窗口背后那块屏幕截下来缩到四分之一再模糊，铺层半透明底色、裁圆角，外圈套个软阴影加一道 1px 高光边——拖动窗口的时候它会自动重新抓底图。

不想让它弹，或者想每次退出都弹，加个 `-Doba.companion=off|auto|always`（或者设环境变量 `OBA_COMPANION`）就行，默认是 `auto`。想提前瞅瞅窗口长啥样，用不着真把游戏弄崩，直接跑这句看演示：

```bash
java -cp <oba的jar> dev.oba.companion.CompanionMain --demo
```

## 不开游戏也能跑

同一个 jar 也能直接丢终端里当离线工具使，帮群友看日志或者塞进脚本里自动化都很顺手：

```bash
java -jar oba-mc1.21.1-neoforge-2.2.1Bate.jar analyze <日志或目录>
java -jar oba-mc1.21.1-neoforge-2.2.1Bate.jar mods <游戏目录>
java -jar oba-mc1.21.1-neoforge-2.2.1Bate.jar mcreator <工程目录>
java -jar oba-mc1.21.1-neoforge-2.2.1Bate.jar watch <游戏目录>
java -jar oba-mc1.21.1-neoforge-2.2.1Bate.jar version
```

- `analyze` 后面什么路径都不跟的话，默认直接读当前目录的 `logs/latest.log` 和 `crash-reports/`。
- 常用开关：`--json` 出机器可读 JSON、`--md` 出 Markdown、`--lang=zh|en` 切中英文、`--game-dir` / `--mods-dir` 手动指目录、`--pick` 只挑某一个模组的证据、`--menu` 进交互菜单、`--quiet` 只吐最终结论。
- 终端配色用 `--color=always|never|auto` 控制，输出重定向到文件的时候会自动关掉颜色。
- 退出码约定：`0` 一切正常、`2` 查出问题了、`64` 命令写错了、`70` 跑的时候出错了。

## 幕后原理和踩过的坑

如果只是想拿来修整合包，看到这其实就已经够用了。下面这些是写给好奇它怎么干活、或者同样在写 MC 工具的朋友看的。

### 一条报错怎么变成一句话结论

整条流水线就六步，控制台、聊天栏、报告文件和弹窗吃的都是同一份数据：

1. **收日志**：挂在 log4j2 上的 appender 逐行接住 ERROR/FATAL，顺带盯着 `crash-reports/` 里有没有冒新文件。
2. **建索引**：扫一遍 `mods/*.jar`，攒好「类全名 → 模组」和「包前缀 → 模组」两张表。
3. **配规则**：拿 52 条正则规则逐条对，同一行日志只留最精准、最专门的那一条。
4. **落栈帧**：异常里每个 `at` 帧先拿类名精准查表；查不到再退回包前缀拉一串候选。撞了同名类就看栈帧上的 jar 提示和模块名来分高下。
5. **打分**：按栈帧离根因有多近、规则自己有多靠谱、正文里有没有直接提到模组 id、是不是好几个栈帧都指着同一个模组，四块加权算分。
6. **出结果**：拼出一句话 headline、元凶卡（模组、文件名、首个栈帧、置信度）、问题清单和下一步建议。

### 收日志踩过的坑

**为啥要挂 log4j2 appender 而不是去读 stdout？** 读 stdout 还得套个额外进程，抓不到服务端重定向之前吐出来的早起日志，还把日志级别弄丢了。直接挂 appender 既能拿到原始 `Level` 和 logger 名，还能在日志写进硬盘之前就先截胡看一眼。

这块踩过好几个让人头大的坑：

- **千万别用 `level.isInRange(Level.ERROR, Level.ALL)`**：log4j2 里严重度的整型值是反着排的（FATAL=100、ERROR=200、INFO=400），那句写出来其实是「从 ERROR 到最啰嗦」，结果一堆无辜的 INFO 全被当报错抓进来了。现在老老实实用 `isMoreSpecificThan(Level.ERROR)`，而且只有 `isMoreSpecificThan(Level.FATAL)` 才算致命。
- **绝对不能在 appender 线程里直接跑分析**：万一撞上一行巨长无比的日志配个回溯正则，整个游戏的日志写盘会被活生生卡死。现在单行硬截到 4096 字符、整轮规则匹配总预算卡死 2 秒，分析全丢给单线程后台队列慢慢跑。
- **别把自己吃进肚子**：带 `[OBA] ` 开头的行直接跳过，不然自己印出来的报告又会被当成新报错套娃分析。
- **防刷屏合并**：5 秒内一模一样的行只分析一回；同一句结论 5 分钟内只喊一次，下次再喊时把重复了几回一起报出来。
- **崩溃报告兜底**：`crash-reports/` 里只要冒出修改时间晚于本场启动的新文件，就会收进时间线；万一游戏关太快没顾上分析，退出钩子临走前会补写一份。

### 模组索引怎么建

归因准不准全看索引打得牢不牢。每个 jar 打开一次，记下 `modId`、显示名、版本、文件名，还有里面所有 `.class` 的全名和包前缀。有四件事是绝对省不了的：

- **别光信加载器给的列表**：NeoForge 的 `IModFileInfo` 吐出来的是联合文件系统的虚拟路径，`Files.isRegularFile` 会直接回 false。以前光信它，16 个模组愣是只扫出 3 个。现在除了看加载器列表，还会无条件把 `<游戏目录>/mods/*.jar` 再亲自扫一遍，按路径去重。
- **把平台自带的 jar 拦在门外**：`libraries/` 里的、`neoforge-`/`forge-` 开头的、`client-extra`、`securejarhandler` 这些都不是玩家装的模组，混进去的话最后归因全在骂加载器。
- **绝不拖慢进游戏**：建索引丢在后台线程池（`min(8, CPU核数)`）并行干，主线程只管派活；只要 `mods/` 文件夹没动过（文件名、大小、修改时间全一样），下次直接跳过去不重扫。
- **套娃模组（jar-in-jar）照样收**：嵌在别的 jar 里的模组多半躺在 `FileSystems.newFileSystem` 打开的 zip 虚拟文件系统里，直接调 `Path.toFile()` 会炸 `UnsupportedOperationException`。所以 OBA 读 jar 一律走流，统一走 `ModFiles`（`isPlainFile` / `contains` / `readAllBytes`），只有确认是本地普通文件才用路径，自己也不去开多余的 zip 文件系统。这样内嵌模组就能算独立来源，出事了一样能单独背锅。

### 归因和置信度咋算的

栈帧落到模组只有两条路：类全名精准撞上索引，或者靠包前缀缩到一个小圈子里。要是两条路都走不通，OBA 就会老实摊手说「没有栈帧能归属到某个模组」，只给你留规则自己的建议——宁可不说，也绝不随便拉个无辜模组背黑锅。

**置信度是加权累加的分，不是概率。** 算法挺直白：

- 每帧起手基础分 `0.30 + 0.10 × 深度`，再乘命中规则自身的可信度。
- 位置加分：根因帧额外 `+0.85`，异常链上其他帧 `+0.35`。
- 折价与加分：帧落在库代码里，或者只靠包片段勉强对上的，整体打个 `0.45` 折；日志正文里直接喊出了模组 id 或文件名的，再补一条证据分。
- 分档和百分比：总分 `≥ 2.0` 叫「极高」，`≥ 0.9` 叫「高」，`≥ 0.45` 叫「中」，再往下是「低」。窗口上看到的百分比其实是 `分数 / 2.5`，封顶 `99%`——正因为它是权重累加不是概率，所以永远不写 100%。低于最低一档时就不点名元凶了。

（注：实验分支在这套算分外面又套了四层紧箍咒——事件拆分、同名类 `0.55` 折价、首帧加分限精确命中、记录栈帧真实行号，前面[这个实验分支改了啥](#这个实验分支改了啥)里写得很细。）

### 误报是怎么挡掉的

- **忽略公共库命名空间**：`org.jetbrains.annotations`、`kotlin`、`com.google`、`org.apache`、`io.netty`、`org.slf4j` 里报缺类，十有八九只是模组忘了打 `provided` 依赖，根本不是崩溃元凶，直接静音——唯独 `net.minecraft.client.` 开头的不放过。
- **平台 jar 不进索引**：上面说过了，压根不在名单里，自然就不会冤枉加载器。
- **采样器名不是模组**：光影报 `could not find sampler named Sampler2` 的时候，`Sampler2` 是着色器自己起的名，绝不拿它去搜模组，只记下「缺采样器」这个事。
- **纯警告不往硬盘乱写报告**：只是 WARN 级别、又没点到任何模组的，就在控制台提一嘴，不落盘——不然那种一秒刷几十条的图形警告，每次开游戏都能多出一堆没人看的垃圾文件。
- **抹掉杂音再判重**：比对两条报错是不是同一件事之前，先把 `Caused by:`、`Exception message:`、`Suppressed:` 这些抬头剥掉，再把数字换成占位符。同一句报错只是换了个坐标或毫秒数，不会被当成两条新问题。

## 自带的 52 条排错规则

OBA 自带 **52 条**现成的正则规则，包圆了加载器依赖、模组文件、Mixin、Access Transformer、类加载、注册表与资源、存档地图、渲染光影、内存卡死、端侧错装、生命周期和 Sinytra Connector 共 12 大类。表格太长，先折起来了，想翻明细直接点开看：

<details>
<summary>点这里展开全部 52 条内置规则</summary>

### 加载器与依赖（6 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `neoforge.missing_dependency` | `Missing or unsupported mandatory dependencies` 那几行 | 缺前置，并点名缺哪个模组 |
| `neoforge.missing_dependency_generic` | 同样的依赖失配，但日志里没有清单行 | 同上，靠上下文猜 |
| `neoforge.incompatible_mod` | `Mod ... requires ... which is missing` | 版本对不上 |
| `neoforge.dependency_version` | `requires <mod> <range>` 里的区间不满足 | 装了但版本太旧/太新 |
| `fml.duplicate_mod` | `Found duplicate mods` | 同一个 modId 出现两份，列出两个文件 |
| `fml.duplicate_mod_alt` | 旧版 FML 的另一种措辞 | 同上 |

### 模组文件本身（3 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `loader.invalid_mod_file` | `InvalidModFileException` / `Missing required field ... in dependency` / `found an invalid mod file` | 一个坏 jar 让整个 mods 目录不加载，点名那个文件 |
| `jar.corrupt` | `zip END header not found` / `invalid CEN header` | jar 下载不全 |
| `jarjar.missing` | `Unable to resolve ... inside jar` | jar-in-jar 里缺依赖 |

### Mixin（6 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `mixin.apply_failed` | `Mixin apply failed` / `MixinTransformerError` | 哪个 mixin、目标类、被谁改坏 |
| `mixin.apply_failed_alt` | 另一种写法 | 同上 |
| `mixin.transformer_error` | `MixinTransformerError` | 同上，走转换器报错的路径 |
| `mixin.config_failed` | `Failed to load mixin config` | mixin 配置文件本身坏了 |
| `mixin.crash` | `org.spongepowered.asm.mixin.throwables.MixinException` | 异常从 mixin 里抛出来 |
| `mixinextras.version` | `MixinExtras` 版本不满足 | MixinExtras 太旧 |

### Access Transformer（3 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `at.final_conflicts` | `Invalid AT final conflicts` / `Invalid access transform final state for target ...` | 两个模组的 AT 把同一个字段改成了相反状态（`public+f` 与 `public-f`） |
| `at.missing_file` | `Access transformer file ... provided by mod ... does not exist` | 模组声明了 AT 文件，但 jar 里没有 |
| `at.merge_failed` | `AccessTransformerList.loadAT` / `Failed to load/merge/apply/read access transformer` | 启动时合并访问转换器失败 |

### 类加载与链接（4 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `class.noclassdef` | `NoClassDefFoundError: <类>` | 哪个类没找到，按包名归属 |
| `class.classnotfound` | `ClassNotFoundException: <类>` | 同上，另一条路径 |
| `class.nosuchmethod` | `NoSuchMethodError` | 调到了不存在的方法，通常是版本错配 |
| `class.nosuchfield` | `NoSuchFieldError` | 同上，字段 |

### 注册表与资源（4 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `registry.missing` | `Unknown registry key` / `Missing registry` | 缺注册项，通常是那条数据包/模组的锅 |
| `registry.duplicate` | `Duplicate registration` | 两个模组抢同一个 id |
| `datapack.load_failed` | `Failed to load datapack` | 数据包解析失败 |
| `resourcepack.load_failed` | `Failed to load resource pack` | 资源包解析失败 |

### 存档与地图（6 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `world.ticking_entity` | `Ticking entity` / `Exception while ticking entity` | 存档里某个实体坏了，给出类型与坐标 |
| `world.ticking_block_entity` | `Ticking block entity` | 方块实体（箱子、机器、刷怪笼）坏了 |
| `world.chunk` | `Region file ... is corrupt/missing` / `has truncated header` / `has an invalid sector` / `Failed to load chunk` | 区块文件坏了 |
| `world.dataversion` | `Data version ... is newer` / `Unknown data version` | 存档来自更新的游戏版本 |
| `world.entity_data` | `Failed to load entity data` / `Invalid entity NBT` | 实体/容器的 NBT 不合法 |
| `world.level_load` | `Failed to load level data or datapacks` | 世界压根没起来，指向存档引用的数据包或模组 |

### 渲染与图形（10 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `opengl.unsupported` | `Unsupported OpenGL version` / 版本低于 3.2 | 驱动太旧 |
| `graphics.unsupported_driver` | `GLFW error 65542`（Microsoft Basic Render） | 没装显卡驱动，走的是软件渲染 |
| `graphics.glfw_init` | `Failed to initialize GLFW` | 窗口/GL 上下文起不来 |
| `graphics.context_lost` | `GL context lost` / `Context lost` | 驱动把上下文丢了 |
| `graphics.shader_compile` | `Shader compile error` / `Could not compile shader` | 哪个着色器编译失败 |
| `graphics.shader_pack` | `Failed to load shader pack` | 光影包加载失败 |
| `graphics.sampler_missing` | `could not find sampler named` | 着色器采样器缺失，指向图形模组/光影 |
| `graphics.framebuffer` | `Framebuffer is not complete` | 帧缓冲不完整，多见于光影 |
| `graphics.mixin_conflict` | `Mixin conflict` / `already transformed` | 两个优化模组改同一个方法 |
| `graphics.family_conflict` | 另一套图形模组家族的冲突措辞 | 同上，换了个说法 |

### 内存与卡死（2 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `memory.outofmemory` | `java.lang.OutOfMemoryError` | 堆不够，给出建议与当前上限 |
| `watchdog.timeout` | 服务器 tick 超过阈值（OBA 自己计时，不认日志） | 哪个阶段卡住，附最后一次操作 |

### 服务端与客户端（2 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `server.client_class` | `NoClassDefFoundError: net.minecraft.client.*` / `Attempted to load class net/minecraft/client/... for invalid dist DEDICATED_SERVER` | 服务端装了仅客户端模组，点名那个类属于谁 |
| `server.client_class_notfound` | `ClassNotFoundException: net.minecraft.client.*` | 同上，另一条路径 |

### 模组生命周期（3 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `mod.loading_failed` | `Mod Loading has failed` / `Failed to create mod instance` | 加载阶段整体失败，按上下文找元凶 |
| `mod.construct_error` | `Failed to complete lifecycle event CONSTRUCT` | 某个模组的构造函数抛了 |
| `manual.debug_crash` | `Manually triggered debug crash` | 不是 bug，按 F3+C 之类主动触发的 |

### Sinytra Connector（3 条）

| 规则 id | 认什么 | 结论指向 |
|---|---|---|
| `connector.intermediary` | `class_1234` / `method_5678` / `field_9012` 这类 intermediary 名 | Fabric 模组在 Connector 下没转好，点名那个 Fabric 模组 |
| `connector.failure` | Connector 自己的报错 | Connector 版本/兼容性问题 |
| `connector.missing_mod` | `Requires ... Fabric API` 之类 | 缺 Fabric 侧前置 |

</details>

## 跨版本适配和抢启动顺序

### 轨道是怎么划的

切轨道不是按小版本号死切，而是看「同一套引擎能不能编过、跑起来脾气一不一样」。1.20.1 到 1.20.2 之间 Forge 改了映射和 reobf；1.20.5 前后 NeoForge 翻修了 tick 事件、还把描述文件搬了家；到了 26.x，连 Java 版本和构建插件都全换了。

**编译期差异：**

| 轨道 | 编译目标 | 构建插件 | 备注 |
|---|---|---|---|
| 1.20.1 Forge | Forge 47 线 | ForgeGradle 6 | 需要 reobf |
| 1.20.2~1.20.4 | Forge 48/49、NeoForge 20.2~20.4 | ForgeGradle 6 / NeoGradle userdev | 只有 Forge 侧需要 reobf |
| 1.20.5~1.20.6 | Forge 50、NeoForge 20.5~20.6 | 同上 | Forge 取消 reobf；描述文件换位置 |
| 1.21.1 | Forge 52、NeoForge 21.1 | 同上 | |
| 26.x（含 26.2 等） | Forge 64~66、NeoForge 26.1.2~26.3 | ForgeGradle 7 / ModDevGradle 2 | Java 25；ForgeGradle 7 重写了 DSL |

**运行期靠反射自己探（不写死编译常量）：**

- **tick 事件**：用 `Class.forName` 挨个试 `event.tick.ServerTickEvent$Post`（新）和 `event.TickEvent$ServerTickEvent`（旧），挂载走 `IEventBus.addListener(Class, Consumer)`，免得不小心往抽象类 `Event` 上挂监听器直接炸个 `IllegalArgumentException`。
- **描述文件**：备了三套模板——Forge 用 `mods-forge.toml`（打包时改名 `mods.toml`），NeoForge 按版本在 `mods.toml` 和 `neoforge.mods.toml` 里挑，构建时自动选。
- **分清客户端和服务端**：老实读 `FMLEnvironment.dist` 或者 `META-INF` 里的加载器标记，**打死不调 `Class.forName("net.minecraft.client.Minecraft")`**——在服务端跑这句会触发 `RuntimeDistCleaner`，抛出来的错还会被 OBA 自己接住，然后反手骂自己「服务端装了仅客户端模组」。

### 抢启动顺序顺便防死锁

采集器必须赶在别的模组构造函数炸之前挂好，不然前面那段报错根本抓不到。实验分支做了三手准备：

1. 描述文件里对加载器和 `minecraft` 的依赖写上了 `ordering="BEFORE"`。FML 只给写了 BEFORE / AFTER 的依赖加排序边，以前写 `NONE` 等于白扔选票。当然这也不算百分百打包票——NeoForge 21.x 起模组构造是并行跑的，只能尽力往前挤。
2. 入口里把 `lifecycle.start()` 挪到 `EarlyLanguage` 之后、客户端字体初始化之前，索引线程和分析线程的优先级也各提了两档（`NORM_PRIORITY + 2`）。
3. 启动路上提前把类加载热好身：`SeenLine`、`LineWindow.Entry` 和两个调度 lambda 会在挂 appender 之前先加载完。不然 log4j 回调线程攥着 `seenLock` 去临时加载类，正好撞上别的模组加载线程死捏着 Mixin 变换器锁——26.2 实机上就是这么大眼瞪小眼活活卡死的。

## 自己跑测试和打包

### 回归检查

仓库根目录躺着一个单文件回归脚本 `ObaRegression.java`，里面装了 13 个真实崩溃案例，直接就能跑：

```bash
java -cp oba-mc1.21.1-neoforge-2.2.1Bate.jar ObaRegression.java examples
```

它只读 `examples/` 下的样本，把模拟文件写进系统临时目录，只要有一项 FAIL 就返回退出码 `1`。测的是双路采集、事件拆分、同名类消歧、旧崩溃报告隔离、手动崩溃这些核心活儿（不测游戏实机启动、GUI 和各版本兼容性）。

### 自己打 jar 包

```bash
cd versions/1.21.1-neoforge && ./gradlew jar   # 只打一条轨道，包在 build/libs/
pwsh tools/build-all.ps1                       # 13 条轨道一起打，全收进 dist/
pwsh tools/build-all.ps1 -Only 26.2-neoforge   # 只打你想要的那一条
```

- `build-all.ps1` 会盯着每条轨道的真实退出码和这次新打出来的 jar，只要有一条翻车，整个构建就报错；默认 `--offline` 离线跑，要联网拉新依赖就加 `-Online`；只有标了镜像的轨道才挂 `mirror.init.gradle`。
- **JDK 版本别装错**：JDK 17（1.20.1 以及 1.20.2~1.20.4 的 Forge）、JDK 21（1.20.5+ 的 NeoForge 与 Forge，还有跑 26.2-NeoForge 的 Gradle）、JDK 25（26.x Forge 和 26.1.2/26.3 NeoForge）。
- 第一次构建得从 `maven.neoforged.net` 和 `maven.minecraftforge.net` 拉依赖；如果本机挂了代理，记得在 `gradle.properties` 里补上 `systemProp.https.proxyHost` 和 `systemProp.https.proxyPort`。

## 代码都放哪了

```text
engine/main/java/dev/oba/
├── core/       规则、归因、报告、文案
├── mod/        游戏内命令、聊天栏排版、采集器、附属进程拉起
├── cli/        命令行入口
├── companion/  崩溃后弹窗（同一个 jar 起的第二个 JVM）
└── loader/     加载器无关接口
src/loader/{forge,neoforge,forge262}/  各轨道的适配实现
versions/<轨道>/                        每条轨道各自独立的构建目录
ObaRegression.java                      真实案例回归检查（仓库根目录）
```

## 目前搞不定的事

- **崩得太早拦不住**：要是连 OBA 自己都还没构造出来（比如刚在找模组或者检依赖就挂了），当场既没窗口也没报告，只能等下次启动时从 `crash-reports/` 里补读。
- **满屏都是原版栈帧的时候指不出模组**：归因得靠栈帧和规则吃饭。如果某个逻辑 Bug 甩出来的 NPE 只有四帧还全落在 Minecraft 自己的代码里，OBA 只能给点通用建议，没法硬指一个模组。
- **看门狗得靠 tick 事件**：要是 `ServerTickEvent$Post` 和 `TickEvent$ServerTickEvent` 两个类名都探不到，日志里会打一行警告然后关掉卡死检测，别的功能照常跑（目前 13 条轨道都探得到）。
- **抢启动顺序只能尽力而为**：`ordering="BEFORE"` 只管 FML 的拓扑排序，NeoForge 21.x 又是并行构造模组；如果别的模组压根没写依赖关系，OBA 还是可能排在它后头。
- **NeoForge 26.2 服务端自带刷屏**：26.2 服务端启动时会刷一串自带的 appender 报错（netty 找不到 kqueue/epoll 原生库），OBA 不会把它当崩溃，但日志里还是会留着。

## 致谢

- 特别感谢 [XinKo_TS](https://space.bilibili.com/1555260755?)、秋落fluff、城南成南 一直以来的支持和维护
- [McreatorDetector-1192](https://github.com/yiyuyan/McreatorDetector-1192) —— MCreator 识别思路的参考实现
- [Sinytra Connector](https://github.com/Sinytra/Connector) —— Fabric 模组在 NeoForge 上的桥接方案
- [NeoForged](https://neoforged.net/) 和 [MinecraftForge](https://github.com/MinecraftForge) —— 加载器与事件体系
- 所有丢来真实整合包和崩溃日志帮着找 Bug 的测试伙伴；特别感谢：[爱睡觉的白洲梓](https://center.mcmod.cn/1203310/)
- DeepSeek 帮忙做多语言翻译

## 开源协议

[GPL-3.0-only](LICENSE)
