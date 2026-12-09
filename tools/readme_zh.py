# -*- coding: utf-8 -*-
"""根 README 与轨道 README 的中文正文。

只放文字；轨道数据从 tools/track_info.py 取，拼装在 tools/gen-readmes.py 里。
"""

# ---------------------------------------------------------------- 规则库

RULES = [
    ("加载器与依赖", [
        ("neoforge.missing_dependency", "`Missing or unsupported mandatory dependencies` 那几行", "缺前置，并点名缺哪个模组"),
        ("neoforge.missing_dependency_generic", "同样的依赖失配，但日志里没有清单行", "同上，靠上下文猜"),
        ("neoforge.incompatible_mod", "`Mod ... requires ... which is missing`", "版本对不上"),
        ("neoforge.dependency_version", "`requires <mod> <range>` 里的区间不满足", "装了但版本太旧/太新"),
        ("fml.duplicate_mod", "`Found duplicate mods`", "同一个 modId 出现两份，列出两个文件"),
        ("fml.duplicate_mod_alt", "旧版 FML 的另一种措辞", "同上"),
    ]),
    ("模组文件本身", [
        ("loader.invalid_mod_file", "`InvalidModFileException` / `Missing required field ... in dependency` / `found an invalid mod file`", "一个坏 jar 让整个 mods 目录不加载，点名那个文件"),
        ("jar.corrupt", "`zip END header not found` / `invalid CEN header`", "jar 下载不全"),
        ("jarjar.missing", "`Unable to resolve ... inside jar`", "jar-in-jar 里缺依赖"),
    ]),
    ("Mixin", [
        ("mixin.apply_failed", "`Mixin apply failed` / `MixinTransformerError`", "哪个 mixin、目标类、被谁改坏"),
        ("mixin.apply_failed_alt", "另一种写法", "同上"),
        ("mixin.transformer_error", "`MixinTransformerError`", "同上，走转换器报错的路径"),
        ("mixin.config_failed", "`Failed to load mixin config`", "mixin 配置文件本身坏了"),
        ("mixin.crash", "`org.spongepowered.asm.mixin.throwables.MixinException`", "异常从 mixin 里抛出来"),
        ("mixinextras.version", "`MixinExtras` 版本不满足", "MixinExtras 太旧"),
    ]),
    ("类加载与链接", [
        ("class.noclassdef", "`NoClassDefFoundError: <类>`", "哪个类没找到，按包名归属"),
        ("class.classnotfound", "`ClassNotFoundException: <类>`", "同上，另一条路径"),
        ("class.nosuchmethod", "`NoSuchMethodError`", "调到了不存在的方法，通常是版本错配"),
        ("class.nosuchfield", "`NoSuchFieldError`", "同上，字段"),
    ]),
    ("注册表与资源", [
        ("registry.missing", "`Unknown registry key` / `Missing registry`", "缺注册项，通常是那条数据包/模组的锅"),
        ("registry.duplicate", "`Duplicate registration`", "两个模组抢同一个 id"),
        ("datapack.load_failed", "`Failed to load datapack`", "数据包解析失败"),
        ("resourcepack.load_failed", "`Failed to load resource pack`", "资源包解析失败"),
    ]),
    ("存档与地图", [
        ("world.ticking_entity", "`Ticking entity` / `Exception while ticking entity`", "存档里某个实体坏了，给出类型与坐标"),
        ("world.ticking_block_entity", "`Ticking block entity`", "方块实体（箱子、机器、刷怪笼）坏了"),
        ("world.chunk", "`Region file ... is corrupt/missing` / `has truncated header` / `has an invalid sector` / `Failed to load chunk`", "区块文件坏了"),
        ("world.dataversion", "`Data version ... is newer` / `Unknown data version`", "存档来自更新的游戏版本"),
        ("world.entity_data", "`Failed to load entity data` / `Invalid entity NBT`", "实体/容器的 NBT 不合法"),
        ("world.level_load", "`Failed to load level data or datapacks`", "世界压根没起来，指向存档引用的数据包或模组"),
    ]),
    ("渲染与图形", [
        ("opengl.unsupported", "`Unsupported OpenGL version` / 版本低于 3.2", "驱动太旧"),
        ("graphics.unsupported_driver", "`GLFW error 65542`（Microsoft Basic Render）", "没装显卡驱动，走的是软件渲染"),
        ("graphics.glfw_init", "`Failed to initialize GLFW`", "窗口/GL 上下文起不来"),
        ("graphics.context_lost", "`GL context lost` / `Context lost`", "驱动把上下文丢了"),
        ("graphics.shader_compile", "`Shader compile error` / `Could not compile shader`", "哪个着色器编译失败"),
        ("graphics.shader_pack", "`Failed to load shader pack`", "光影包加载失败"),
        ("graphics.sampler_missing", "`could not find sampler named`", "着色器采样器缺失，指向图形模组/光影"),
        ("graphics.framebuffer", "`Framebuffer is not complete`", "帧缓冲不完整，多见于光影"),
        ("graphics.mixin_conflict", "`Mixin conflict` / `already transformed`", "两个优化模组改同一个方法"),
        ("graphics.family_conflict", "另一套图形模组家族的冲突措辞", "同上，换了个说法"),
    ]),
    ("内存与卡死", [
        ("memory.outofmemory", "`java.lang.OutOfMemoryError`", "堆不够，给出建议与当前上限"),
        ("watchdog.timeout", "服务器 tick 超过阈值（OBA 自己计时，不认日志）", "哪个阶段卡住，附最后一次操作"),
    ]),
    ("服务端与客户端", [
        ("server.client_class", "`NoClassDefFoundError: net.minecraft.client.*` / `Attempted to load class net/minecraft/client/... for invalid dist DEDICATED_SERVER`", "服务端装了仅客户端模组，点名那个类属于谁"),
        ("server.client_class_notfound", "`ClassNotFoundException: net.minecraft.client.*`", "同上，另一条路径"),
    ]),
    ("模组生命周期", [
        ("mod.loading_failed", "`Mod Loading has failed` / `Failed to create mod instance`", "加载阶段整体失败，按上下文找元凶"),
        ("mod.construct_error", "`Failed to complete lifecycle event CONSTRUCT`", "某个模组的构造函数抛了"),
        ("manual.debug_crash", "`Manually triggered debug crash`", "不是 bug，按 F3+C 之类主动触发的"),
    ]),
    ("Sinytra Connector", [
        ("connector.intermediary", "`class_1234` / `method_5678` / `field_9012` 这类 intermediary 名", "Fabric 模组在 Connector 下没转好，点名那个 Fabric 模组"),
        ("connector.failure", "Connector 自己的报错", "Connector 版本/兼容性问题"),
        ("connector.missing_mod", "`Requires ... Fabric API` 之类", "缺 Fabric 侧前置"),
    ]),
]

# ---------------------------------------------------------------- 处理得了的情况

CASES = [
    ("缺前置模组", "点名缺的是哪个、要求什么版本区间", "规则 `neoforge.missing_dependency*`"),
    ("模组版本对不上", "指出是「版本太旧」还是「要求更高」，给区间", "规则 `neoforge.dependency_version` / `incompatible_mod`"),
    ("modId 重复", "列出两个文件名，让人删掉旧的", "规则 `fml.duplicate_mod*`"),
    ("一个 jar 让整个 mods 目录都不加载", "点名那个 jar，并说明 1.20.2~1.20.4 要求 `mandatory` 字段", "规则 `loader.invalid_mod_file`"),
    ("jar 下载不全", "提示重新下载，给文件名", "规则 `jar.corrupt`"),
    ("Mixin 应用失败", "定位到 mixin 类与目标类，指出被哪个模组改坏", "规则 `mixin.*`"),
    ("类找不到 / 方法字段不存在", "按包名归属到模组；库命名空间（`org.jetbrains`、`kotlin`、`com.google`）默认不报", "规则 `class.*` + 噪声过滤"),
    ("注册表缺项、重复注册", "指向注册项名与涉及模组", "规则 `registry.*`"),
    ("数据包 / 资源包解析失败", "给包名与第一条解析错误", "规则 `datapack.*` / `resourcepack.*`"),
    ("存档里的实体坏了", "给实体类型、坐标、异常首行", "规则 `world.ticking_entity`"),
    ("方块实体坏了（箱子、机器、刷怪笼）", "给方块坐标与异常", "规则 `world.ticking_block_entity`"),
    ("区块文件损坏（截断、扇区越界）", "指出是哪个 `.mca`，建议从备份恢复或删掉那一块", "规则 `world.chunk`"),
    ("存档来自更新的版本", "说明 DataVersion 不匹配，降级不是模组能解决的", "规则 `world.dataversion`"),
    ("实体/容器的 NBT 不合法", "指向那条实体数据，提示多半是删过模组", "规则 `world.entity_data`"),
    ("世界压根没起来", "指向存档引用的数据包或模组", "规则 `world.level_load`"),
    ("显卡驱动太旧 / 走软件渲染", "说清楚是驱动问题，不是模组", "规则 `opengl.*` / `graphics.unsupported_driver`"),
    ("着色器编译失败、采样器缺失、帧缓冲不完整", "指向图形模组或光影包", "规则 `graphics.shader*` / `sampler_missing` / `framebuffer`"),
    ("两个优化模组改同一个方法", "点名冲突的双方", "规则 `graphics.mixin_conflict` / `family_conflict`"),
    ("内存不够", "给出当前上限与「加 -Xmx」的建议", "规则 `memory.outofmemory`"),
    ("服务器卡死（tick 不推进）", "OBA 自己按 tick 间隔计时，报出卡住的阶段", "看门狗 `watchdog.timeout`"),
    ("服务端装了仅客户端模组", "点名那个类属于哪个模组，建议从服务端 mods 里拿掉", "规则 `server.client_class*`"),
    ("Sinytra Connector 下的 Fabric 模组", "用 intermediary 名反查，点名 Fabric 模组", "规则 `connector.*`"),
    ("MCreator 生成的工作区", "按 MCreator 的目录/命名特征认出来，给专门的建议", "`McreatorDetector`"),
    ("崩在 OBA 自己构造之前", "没有窗口也没有报告，靠下一次启动读 `crash-reports/` 补一份", "退出钩子 + 启动补读"),
    ("正常退出但这一场有错误", "附属进程照样开窗，顶栏写「出过错误」", "交接 JSON 里的 `capturedErrors`"),
    ("崩在原生库、被任务管理器结束", "关闭钩子不跑，退化成读本场新增的崩溃报告", "`CrashReporter`"),
    ("模组把别的模组套在 jar 里（jar-in-jar）", "内嵌的那个模组单算一个来源，照样能索引、能定元凶", "`ModSource` 流式读取 + `ModFiles` 分流"),
]

# ---------------------------------------------------------------- 根 README

def root(tracks):
    support = "\n".join(
        "| {mc} | {loader} | {java} | `{jar}` |".format(
            mc=t["mc_zh"], loader=t["loader_zh"].replace("**", ""), java=t["java"], jar=t["jar"])
        for t in tracks.values())

    rules_total = sum(len(rows) for _, rows in RULES)
    rules_block = []
    for cat, rows in RULES:
        rules_block.append("### %s（%d 条）\n\n| 规则 id | 认什么 | 结论指向 |\n|---|---|---|\n%s\n"
                           % (cat, len(rows),
                              "\n".join("| `%s` | %s | %s |" % (rid, what, where) for rid, what, where in rows)))
    rules_block = "\n".join(rules_block)

    cases = "\n".join("| %s | %s | %s |" % (a, b, c) for a, b, c in CASES)

    return f"""# One BUG Among Us

**把 Minecraft 的崩溃翻译成一句人话。**

它读三种东西：游戏日志、崩溃报告、mods 目录里的 jar。读完给一条结论——哪个模组、可信度多少、下一步做什么。不装驱动、不改配置、不动任何模组文件。

- 客户端和服务端都能跑：服务端没有聊天栏时结论走控制台
- 十六条版本轨道，从 1.20.1 到 26.3：Forge、NeoForge 各一条线，外加三条标了 beta 的 Fabric 线
- 一个 jar 同时带游戏内命令、命令行和崩溃后的独立窗口

> **只读**：OBA 只写自己那份报告和日志，不改动、不移动、不删除任何模组文件。

## 目录

- [这是什么](#这是什么)
- [支持范围](#支持范围)
- [一条错误怎么变成结论](#一条错误怎么变成结论)
- [采集：日志与崩溃报告](#采集日志与崩溃报告)
- [模组索引](#模组索引)
- [归因与置信度](#归因与置信度)
- [规则库](#规则库)
- [误报是怎么排掉的](#误报是怎么排掉的)
- [跨版本适配](#跨版本适配)
- [处理得了的情况](#处理得了的情况)
- [游戏内界面](#游戏内界面)
- [崩溃之后的附属进程](#崩溃之后的附属进程)
- [命令行](#命令行)
- [卡顿归因](#卡顿归因)
- [内存转储](#内存转储)
- [配置文件](#配置文件)
- [主动诊断](#主动诊断)
- [模组接口](#模组接口)
- [规则库文件](#规则库文件)
- [构建](#构建)
- [目录结构](#目录结构)
- [已知限制](#已知限制)
- [许可](#许可)

## 这是什么

模组崩溃的日志很长，真正有用的往往只有一行 `Caused by:` 加一段栈。人的做法是往上翻、找 `at` 里带模组包名的那几帧、确认那个包属于哪个模组。OBA 把这几步做成固定流程：日志进来，规则先认出「这是哪一类错误」，栈帧再落到具体模组，最后合成一句话结论和一张问题清单。

它不猜。每条结论都带着出处：命中了哪条规则、哪一行日志、哪个栈帧、哪个 jar。

## 支持范围

| Minecraft | 加载器 | Java | 产物 |
|---|---|---|---|
{support}

1.20.1 只有 Forge；1.20.2 到 1.21.x 每个区间 Forge 与 NeoForge 各一条；26.2 两条。同一区间的 Forge 与 NeoForge 版本共用一份引擎代码，只在适配层分开。

## 一条错误怎么变成结论

1. **收**：log4j2 上的 appender 逐行接住 ERROR/FATAL；`crash-reports/` 里出现的新文件也一起收进来。
2. **索引**：扫 `mods/*.jar`，建两张表——类全名到模组、包前缀到模组。
3. **认规则**：{rules_total} 条正则规则逐条匹配。同一条日志只留最专门的那条结论。
4. **认栈帧**：异常里每个 `at` 的类名拿去查索引；查不到就用包前缀做模糊匹配，得出一组候选。
5. **打分**：栈帧离根因多远、规则严重度、模组 id 有没有出现在日志正文里、多个栈帧是不是指向同一个模组——四项加权。
6. **出结论**：一句话 headline、元凶卡（模组、文件、首个栈帧、置信度）、问题清单、建议。控制台、聊天栏、报告文件、附属进程窗口用的是同一份数据。

## 采集：日志与崩溃报告

**为什么挂在 appender 上**：从 stdout 里读要额外起进程，抓不到服务端控制台重定向之前的行，也分不清级别。appender 能拿到 `Level` 与 logger 名，还能在写盘之前就看见这一行。

几个细节是踩出来的：

- 级别判定不能用 `level.isInRange(Level.ERROR, Level.ALL)`。log4j2 里严重度的 int 是反序的（FATAL=100、ERROR=200、INFO=400），这句读作「ERROR 到最啰嗦」，INFO 会被算成错误。现在用 `isMoreSpecificThan(Level.ERROR)`，并且只有 `isMoreSpecificThan(Level.FATAL)` 才算致命。
- 分析不能跑在 appender 线程上。一行超长日志配上回溯型正则，会把整个日志写盘堵死；现在行内容截到 4096 字符、规则总预算 2 秒，分析丢到一个单线程队列里跑。
- 不抓自己：带 `[OBA] ` 前缀的行直接跳过，否则报告本身会被当成新错误再分析一遍。
- 重复行合并：5 秒内同一行只分析一次；同一句结论 5 分钟只播一次，重复次数在下一次播报时一起给。
- 崩溃报告：`crash-reports/` 里的新文件（按修改时间晚于本场开始）会被读进时间线；退出时如果没来得及分析，退出钩子补写一份。

## 模组索引

索引是归因的地基。每个 jar 打开一次，记下：`modId`、显示名、版本、文件名，以及 jar 里所有 `.class` 的全名与包前缀。

三件必须做的事：

- **不只信加载器给的路径**。NeoForge 的 `IModFileInfo` 给的是联合文件系统的虚拟路径，`Files.isRegularFile` 不成立；只按它扫，16 个模组能只索引到 3 个。所以加载器列表之外，无条件再扫一遍 `<游戏目录>/mods/*.jar`，按路径去重。
- **平台自带的 jar 不进索引**。`libraries/` 下的、`neoforge-`/`forge-` 开头的、`client-extra`、`securejarhandler` 这些不是模组，混进来会让归因指着加载器本身。
- **不挡启动**。索引在后台线程池（`min(8, 核数)`）里并行做，主线程只登记任务；模组目录没变（名字+大小+修改时间一致）就跳过重扫。
- **套在别的 jar 里的模组也读**。jar-in-jar 的模组路径常常不在默认文件系统上（`FileSystems.newFileSystem` 打开的 zip 里），`Path.toFile()` 会抛 `UnsupportedOperationException`。所以读 jar 一律走流，路径只在确实是本地文件时才用；读取入口统一在 `ModFiles`（`isPlainFile` / `contains` / `readAllBytes`），OBA 自己也不去开 zip 文件系统。这样内嵌模组算独立来源，能单独索引、单独背锅。

## 归因与置信度

栈帧落到模组只有两条路：类全名命中索引，或者包前缀命中索引里唯一/少数几个模组。两条都走不通时，结论里写「没有栈帧能归属到某个模组」，只保留规则本身的建议——这比硬点一个模组要好。

置信度是加权和，不是概率。每帧的基础分是 `0.30 + 0.10 × 深度`，再乘命中规则自身的可信度：根因帧再加
0.85，异常链上的其它帧加 0.35；帧落在库代码里，或者只靠包片段对得上，整体乘 0.45 折价。日志正文里
出现模组 id 或文件名，另外补一项证据分。

分数 ≥ 2.0 记「极高」、≥ 0.9「高」、≥ 0.45「中」，其余「低」。界面上的百分比是 `分数 / 2.5` 封顶 99%，
所以最高显示 99% 而不是 100%——分数是累加的权重，不是概率。低于最低一档时不给元凶，只写「没有栈帧
落在某个模组上」。

## 规则库

{rules_block}

## 误报是怎么排掉的

- **库命名空间**：`org.jetbrains.annotations`、`kotlin`、`com.google`、`org.apache`、`io.netty`、`org.slf4j` 这些包里的类找不到，本身不代表问题（很多模组忘了打 `provided` 依赖）。这类缺失不报，除非类名以 `net.minecraft.client.` 开头。
- **平台 jar**：见上，索引里没有它们，加载器就不会被当元凶。
- **采样器名不是模组**：着色器报 `could not find sampler named Sampler2` 时，`Sampler2` 是着色器自己起的名字，不能拿它查模组。这条规则只取「采样器缺失」这个事实。
- **纯警告不落盘**：只有警告级别、又没点到模组的命中，只在控制台播一次，不生成报告文件。否则「每帧一条」的图形警告会让人每次启动都多一份没人看的文件。
- **同一句只出一条**：比较之前先剥掉 `Caused by:`、`Exception message:`、`Suppressed:` 这些前缀，再把数字换成占位符。同一句日志换了个坐标或毫秒数，不会被算成两条问题。

## 跨版本适配

**轨道怎么切**：按「同一份引擎代码能编过、运行期行为一致」来切，而不是按小版本。1.20.1 与 1.20.2 之间 Forge 的映射和 reobf 都变了，1.20.5 前后 NeoForge 重做了 tick 事件和描述文件位置，1.21.1 与 26.2 的 Java 版本与构建插件也不一样。

**编译期**：

| 轨道 | 编译目标 | 构建插件 | 备注 |
|---|---|---|---|
| 1.20.1 Forge | Forge 47 线 | ForgeGradle 6 | 需要 reobf |
| 1.20.2~1.20.4 | Forge 48/49、NeoForge 20.2~20.4 | ForgeGradle 6 / NeoGradle userdev | Forge 侧需要 reobf，NeoForge 侧不需要 |
| 1.20.5~1.20.6 | Forge 50、NeoForge 20.5~20.6 | 同上 | Forge 取消 reobf；描述文件换位置 |
| 1.21.1 | Forge 52、NeoForge 21.1 | 同上 | |
| 26.1.2 / 26.2 / 26.3 | Forge 64/65/66、NeoForge 26.1.2/26.2/26.3 | ForgeGradle 7 / ModDevGradle 2 | Java 25；ForgeGradle 7 重写了 DSL |
| 26.1.2 / 26.2 / 26.3 Fabric | Fabric Loader 0.20.1、Fabric API 0.145~0.167 | fabric-loom 1.20 | 标 beta；Fabric API 是前置依赖 |

**运行期探测**（不靠编译期常量，靠反射问一遍）：

- tick 事件：`event.tick.ServerTickEvent$Post`（新）与 `event.TickEvent$ServerTickEvent`（旧）两个类名依次 `Class.forName`，挂载走 `IEventBus.addListener(Class, Consumer)`，避免给抽象类 `Event` 注册监听器（那会直接抛 `IllegalArgumentException`）。
- 描述文件：`META-INF/neoforge.mods.toml` 与 `META-INF/mods.toml` 三份模板——Forge 用 `mods-forge.toml`（打出来叫 `mods.toml`），NeoForge 侧按版本选 `mods.toml` 或
  `neoforge.mods.toml`；构建时按轨道挑一份。
- 客户端/服务端判定：只读 `FMLEnvironment.dist`，或者读 `META-INF` 里的加载器标记。绝不 `Class.forName("net.minecraft.client.Minecraft")`——在服务端上这行会触发 `RuntimeDistCleaner`，抛出的错误还会被 OBA 自己当成「服务端装了仅客户端模组」报出来。

## 处理得了的情况

| 现象 | OBA 怎么做 | 靠什么 |
|---|---|---|
{cases}

## 游戏内界面

`/oba` 是一棵命令树，等价于把 CLI 搬进聊天栏：`help`、`status`、`report`、`mods`、`mcreator`、
`analyze`、`crash`、`info`，外加两个排障用的 `reindex`（丢掉索引重扫模组）和 `threads`（把线程栈写进报告）。每个可点的条目挂 `ClickEvent`，点一下就执行。

聊天栏不是等宽字体：空格 4 px、小写字母约 6 px、汉字 9 px、粗体每字多 1 px。终端那份 100 列的排版直接塞进聊天栏会被折得七零八落，所以进游戏前会按像素宽度重排（`GameUi.lines`），分隔线用制表符系列字符压成一条。

## 崩溃之后的附属进程

有些崩溃来不及说话：崩在原生库、被任务管理器结束、加载阶段就断了。这时游戏里的代码一行都跑不到，聊天栏里刚播的结论也跟着消失。

OBA 的处理是：客户端启动时用 `javaw -cp <同一个 jar>` 再起一个 JVM，入口 `dev.oba.companion.CompanionMain`，classpath 就是 OBA 自己这个 jar，没有单独的 exe，也不用把界面解到临时目录。它只做一件事——等游戏进程消失，读交接文件，开窗。

| 这一场的情况 | 顶栏 | 弹窗 |
|---|---|---|
| 没有错误，正常退出 | 正常退出 | 不弹 |
| 捕获过错误但没崩 | 出过错误 | 弹 |
| 崩了（有新崩溃报告，或交接文件标了） | 崩溃 | 弹并抢前台 |
| 崩在 OBA 构造之前 | —— | 什么都没有 |

交接文件写在 `logs/oba-companion/handoff-*.json`：一句话结论、元凶、问题清单（含规则名）、时间线、环境、报告全文，另带一份 Markdown 版报告。窗口左边是结论/元凶/问题清单，右边是报告、纯文本、时间线、环境、原始 JSON 五个页签；报告页默认按 Markdown 排版（标题、列表、引用、表格、代码块），渲染器是自己写的一小段转换加 `JEditorPane`，没有拉第三方库。底栏有「报告 / 游戏日志 / OBA 日志 / 转储目录 / logs 目录」几个直开按钮，找不到的文件不会报错。游戏里跑 `/oba report`、`/oba analyze`、`/oba threads` 这类输出很长的命令时，内容不再往聊天栏里灌，而是直接交给这个窗口显示。

窗口本身是毛玻璃效果：背后一块屏幕截图缩到四分之一再模糊，铺一层半透明着色，外层圆角裁剪，外圈加软阴影和一道高光边。Windows 没有公开的「背景模糊」接口，所以底图是截出来的——挪动窗口时会重新抓一块。

开关 `-Doba.companion=off|auto|always`（或 `OBA_COMPANION`），默认 `auto`。不想等崩溃：`java -cp <jar> dev.oba.companion.CompanionMain --demo`。

## 命令行

```text
java -jar oba-mc1.21.1-2.1.0.jar analyze <日志或目录>
java -jar oba-mc1.21.1-2.1.0.jar mods <游戏目录>
java -jar oba-mc1.21.1-2.1.0.jar mcreator <工程目录>
java -jar oba-mc1.21.1-2.1.0.jar watch <游戏目录>
java -jar oba-mc1.21.1-2.1.0.jar version
java -jar oba-mc1.21.1-2.1.0.jar dump --level game
```

`analyze` 不带路径时读当前目录的 `logs/latest.log` 与 `crash-reports/`。常用开关：`--json` 出机器可读
结果、`--md` 出 Markdown、`--lang=zh|en` 换语言、`--game-dir` / `--mods-dir` 指定目录、`--pick` 只
挑某个模组的证据、`--menu` 直接进交互菜单、`--quiet` 只留结论。输出带颜色，`--color=always|never|auto`
控制，重定向到文件时自动关掉。

## 卡顿归因

错误会留下栈，卡顿不会。这一块用采样的办法补上这个空档：不看日志，直接看「这几百毫秒服务器线程在跑谁」。

**采样循环**。一个守护线程（`oba-lag`）按 10 毫秒的基准间隔取一次服务器线程的状态：客户端没有服务器线程就盯渲染线程。只有状态是 `RUNNABLE` 才去取栈（`Thread.getStackTrace()`），从栈顶往下找第一个归属到模组的帧。没有埋点，没有 agent，没有本地库。

间隔加了随机抖动（±5 毫秒）。原因是服务器 tick 是 50 毫秒一轮，固定 10 毫秒会和它共振，采出来的样本老是落在同一个位置——这跟 async-profiler 提醒的「采样要避开与被观测者的周期同步」是一回事。

**两种采样模式**，`-Doba.lag.mode=cpu|wall|both`，默认 `cpu`：

- `cpu`：只数 `RUNNABLE` 的样本，回答「CPU 花在谁身上」。
- `wall`：把 `BLOCKED` / `WAITING` / `TIMED_WAITING` 也算进来，前提是卡在模组的帧里，回答「谁让别人等」。抢锁、等异步结果这类卡顿只有它能看见。
- `both`：两条都记。

这就是 async-profiler 的 cpu 模式与 wall 模式的区别，这里只是换成了纯 Java 的取栈方式。

**归属**，`ModIndex` 三层：

1. 类的 `ProtectionDomain` 给出 jar 路径，jar 文件名对回模组 id——多数情况走到这里；
2. 失败时按「类名里是否出现模组 id」猜，长的优先，免得 `create` 抢走 `createaddition` 的类；
3. 都认不出就记一次 miss，报告里单独列「直接认出 / 猜出 / 没认出」三个计数，不把猜的当结论。

不按 `ClassLoader` 分组：模组几乎共用一个加载器，按它分等于没分。

**什么时候出结论**。一段连续忙碌超过 100 毫秒（`-Doba.lag.stall` 可调）才算卡顿，结束时把这一段里的样本按模组聚合，取前三个（占比低于 10% 的丢掉），同时留前三条调用链，例如：

```
320 ms（含等待）· create 62% / modernfix 21%
create <- flywheel <- modernfix
```

平时只有一次状态查询的开销；取栈只在线程真在跑的时候发生。

**内存那边**。每秒读一次 `ThreadMXBean#getThreadAllocatedBytes`，涨幅超过 8 MB/秒（`-Doba.lag.allocMB`）就把当时栈顶的模组记下来。它说明谁在疯狂分配，不说明谁把内存留住了——后者只能靠堆转储按类来源聚合，OBA 的内存转储那节就是干这个的。

**JFR 可选**。`-Doba.lag.jfr=on` 会同时开一份常驻的 JFR 记录，只滚最近两分钟、不落盘；卡顿超过 500 毫秒自动把这段记录存成 `OBADump/jfr-<时间>-stall-<耗时>.jfr`，也可以 `/oba lag jfr` 手动存。用 `jdk.ExecutionSample`、`jdk.JavaMonitorEnter`、`jdk.ObjectAllocationSample` 三个事件，拿到的正是采样器给不出的「为什么等」——锁竞争、GC、IO 都带原因。看这种文件用 JDK 自带的 JMC。

默认不开：JFR 自身有开销，文件也大。它是「我要交给别人分析」时才值得开的东西。

**内存归因**。分配尖峰不只有总量：采样时命中的那个模组会被记一笔，`/oba lag alloc` 按累计速率从大到小排。它只是近似——一个尖峰可能是好几个模组交替抛对象堆出来的，所以这张表回答「像谁」，不回答「一定是谁」。

**观察者**。采样器不做 IO、不打印，只在「一段卡顿结束」和「分配尖峰」两个时刻通知订阅者（`LagProfiler.Observer`）。命令行、游戏内、以后可能加的自动上报都从同一处拿结论，不用各自再算一遍。

**tick 耗时是真的量的**。适配层现在有两个回调：tick 开始时记一笔 `System.nanoTime()`，结束时算差值。Forge 1.20.x 与 NeoForge 20.2~20.4 用 `Phase.START`/`Phase.END`，NeoForge 20.5 起用 `ServerTickEvent$Pre`/`Post`，Fabric 用 `START_SERVER_TICK`/`END_SERVER_TICK`。26.x 的 Forge 把事件类拆去了别处、本机没能核实位置，那两条轨道只挂结束回调，耗时按「两次 tick 间隔减 50 毫秒」估，报告里标 `estimated`，不和量出来的混在一起。

滚动窗口留 600 个 tick，算 p50/p95/p99 与最长一次；超过 55 毫秒（`-Doba.lag.tick`）记一条「慢 tick」，连同那段时间里采样到的模组一起存，最多留 20 条。

**火焰图能导出了**。采样线程顺便把命中的完整调用链（最多 8 层）折成 `modid <- modid` 的折叠栈，边采边累加；`/oba lag flame` 或命令行 `oba lag flame` 会把当前结果写成两份文件：

```
<游戏目录>/OBAlag/OBAlag20261125-231845.md
<游戏目录>/OBAlag/OBAlag20261125-231845.json
```

Markdown 是给人看的：tick 分位表、慢 tick 表、卡顿段表、以及用缩进和百分比画出来的文字火焰图。JSON 是给工具看的：`flame.rows` 每行一个矩形，`d`/`o`/`w`/`c`/`l` 分别是深度、起点千分比、宽度千分比、样本数、标签——宽度按样本数算，和 speedscope 的 `sampled` 格式同一种思路，但字段刻意压短，几百行也不会太大。

写文件的同时会弹一个附属进程窗口，第一页是按这些矩形画出来的色块火焰图（悬停显示「标签 · 样本数 · 百分比」，宽度小于 60 像素不写字），第二页是同一份 Markdown 原文。窗口关掉不影响文件。

**怎么看**：游戏内 `/oba lag`、`/oba lag reset`、`/oba lag jfr`、`/oba lag alloc`、`/oba lag flame`；命令行 `oba lag`（短写 `lg`）。分配尖峰会按模组累计，`/oba lag alloc` 直接排一张「谁在抛对象」的表。输出是状态行（间隔、模式、线程、采样数、卡顿数、最长一段、JFR 开关）、tick 分位、归属计数、最近一段卡顿与调用链、分配尖峰、累计前五。

**没做的，说清楚**：

- **火焰图是折叠栈，不是逐帧时间轴**。存的是「链 → 样本数」，不是每个样本的时间戳，所以画不出 spark 那种「按时间轴排列的时段图」，也点不开某一次具体的卡顿。要看时间轴请开 JFR。
- **没有 `AsyncGetCallTrace`**。那是 JVM 内部接口，pure Java 调不到；`getStackTrace()` 只能在安全点取，短促的热点可能被平滑掉。抖动只能减轻共振，消不掉安全点偏差。
- **没有 Mixin 埋点、没有 Java Agent 插桩**。前者要为每个版本维护 Mixin 配置，后者要求玩家加 `-javaagent` 和一份独立的 agent jar——和「丢进 mods 就能用」的定位冲突。真要逐调用归因，开 JFR 比自建 agent 省事。
- **26.x 的 Forge 拿不到 tick 开始**。`forge-26.x` 的 userdev 包里找不到 `TickEvent` 类，硬写编译期类型会把那两条轨道编挂，所以只挂结束、耗时按间隔估算并标注。

参考过的东西：spark 的采样与阈值思路、async-profiler 的 cpu/wall 双模式与抖动、JFR 的事件模型、Observable 的订阅式输出。没有把任何一个搬进仓库——OBA 只带自己的代码。

## 内存转储

普通崩溃看日志就够了，但有一类问题日志里只剩一句话：堆越用越满最后 OOM、卡死在原生库、GC 之后内存还是回不去。
这些要看的是进程内存本身，而能看懂它的是 WinDbg 那类工具。OBA 在这条路上只做一件事：把现场按标准格式拍下来，交给会用的人。

### 三条触发路径

| 谁触发 | 怎么用 | 什么时候合适 |
|---|---|---|
| JVM 参数 | `-Doba.dump=always` | 想复现「越玩越卡」，进游戏就有一份基线 |
| 引擎自己 | 捕获到致命错误、或连续几次 GC 后堆仍停在阈值以上 | 崩了以后自动留现场，不用手快 |
| 手动 | 游戏内 `/oba dump`、命令行 `oba dump`、代码里 `ObaDump.capture("原因")` | 正卡着的时候自己按一下 |

### 档位

写的是 Windows 的 minidump（`dbghelp!MiniDumpWriteDump`），不是自己拼的格式，所以 WinDbg / Visual Studio 都能直接打开。

| 档位 | 内容 | 体积量级 | 适合看什么 |
|---|---|---|---|
| `threads` | 线程栈、模块表、句柄 | 几 MB | 谁在等锁、哪个线程占满 CPU |
| `game`（默认） | 上面这些 + 数据段、进程/线程数据、栈上引用到的内存 | 几十 MB | 游戏与模组自己持有的对象 |
| `full` | 整个进程地址空间 + 一份 Java 堆（`.hprof`） | 几百 MB 到 1 GB 以上 | 堆里的对象、谁持有谁（`!dumpheap` / MAT） |

`full` 才顺带导出 Java 堆：其余两档本来就是冲着「体积别太大」设计的。
实测（NeoForge 1.21.1 服务端、堆上限 2 GB）：`threads` 约 1 MB，`game` 约 8 MB；把堆压到 1 GB 再跑 `full`，得到 878 MB 的 `.dmp` 加 386 MB 的 `.hprof`。客户端挂整合包会比这更肥。

### 配置

第一次运行会写一份 `OBADump/dumpconfig`，全是可以手改的 `key=value`：

```ini
enabled=true        # 总开关，false 时三条路径都不写
level=game          # threads / game / full
format=both         # minidump / heap / both
keep=3              # 目录里最多留几组，超了按时间删最旧的
on_crash=true       # 捕获到致命错误时自动写
on_gc_leak=true     # 怀疑堆泄漏时自动写
on_request=true     # 允许 /oba dump 与命令行手动写
leak_threshold=0.85 # 连续几次 GC 后堆占用仍高于这个比例就算疑似泄漏
```

`-Doba.dump.level` / `-Doba.dump.format` 可以临时盖过文件里的设置，命令行 `--level` / `--dump-format` 只影响这一次，不写回配置。

### 产物

```
OBADump/
  dumpconfig                      配置
  oba-dump-20261105-205130.dmp    minidump
  oba-dump-20261105-205130.hprof  Java 堆（只有 full 档）
  oba-dump-20261105-205130.txt    说明：时间、原因、档位、进程与堆信息、模组清单、这一次的结论
  oba-dump-helper.ps1             调 dbghelp 的小脚本，删了会自动重建
```

说明文件里不含任何内存内容，只记「这是什么、怎么来的、当时什么情况」。用 WinDbg 打开 `.dmp` 之后，
`!analyze -v` 看崩溃点，`~*k` 看所有线程栈，`!dumpheap -stat` 看对象分布。

### 利弊

好处很实在：OOM、GC 泄漏、原生库崩溃、死锁这几类问题，日志能告诉你的只有「它发生了」，转储能告诉你「谁干的」。

代价也说清楚：

- **文件很大**。`game` 档几十兆，`full` 档连带堆常上一 GB，磁盘吃紧的机器别把 `keep` 开大。
- **写的时候会卡一下**。`threads` / `game` 通常是几百毫秒到两三秒；`full` 要遍历整个地址空间，几秒到十几秒，这段时间游戏是停的。
- **里面有敏感数据**。转储是进程内存的快照，可能含聊天记录、服务器地址、账号令牌、其它程序的路径。
  分享之前请自己过一遍，只发给信得过的排查人；不确定就把 `level` 降到 `game` 或 `threads`。
- **不是所有环境都行**。Windows 上靠 `dbghelp.dll`，Linux / macOS 上这条功能直接不启用（日志里会说一句）。
  另外 Java 堆导出走 HotSpot 的 `HotSpotDiagnosticMXBean`，非 HotSpot 的 JVM 上没有。

### 两条底线

- **不改内存**。`MiniDumpWriteDump` 是只读的：系统把进程内存*复制*成文件，OBA 不写回、不改对象、不动堆。
  导堆时 `dumpHeap(path, false)` 的 `false` 就是「不要先做一次 Full GC」——那个参数传 `true` 会真的动到堆，所以不传。
- **超过 1000 MB 会先提醒**。转储开始前按堆上限估一次体积，超过 1000 MB 就先在控制台/聊天栏说一句；写完之后如果实际大小还是超过，再提醒一次并给出文件路径。这个阈值可以用 `-Doba.dump.largeMB=` 改。
- **不外传**。所有文件只落在本机 `OBADump/`，不发网络请求、不上传、不联网校验。要不要交出去，由你决定。

## 配置文件

所有开关集中在一个文件：`<游戏目录>/config/oba/oba.properties`。第一次启动时生成，带中文注释；之后
OBA 只往里补新键，已经改过的值不会被覆盖。改完存盘，`/oba config reload` 生效，不用重启。

按组排列，常用的那些：

| 键 | 默认 | 作用 |
| --- | --- | --- |
| `enabled` | `true` | 总开关。关掉之后 OBA 什么都不做，连日志都不看 |
| `diag.log` | `true` | 要不要接游戏日志。关掉只剩手动命令 |
| `diag.log.fatalOnly` | `false` | 只处理致命错误，跳过普通 ERROR |
| `diag.probe` | `true` | 主动诊断总开关 |
| `diag.probe.delay` / `interval` | `120` / `600` | 进游戏多久跑第一次、之后多久复查一次（秒，0 = 只跑一次） |
| `lag.enabled` | `true` | 卡顿归因（采样线程） |
| `lag.mode` | `cpu` | `cpu` 只看真在跑的时间，`wall` 把等待也算进去 |
| `lag.stall` | `100` | 连续忙碌多少毫秒才算一段卡顿（毫秒） |
| `lag.tick` | `55` | 超过多少毫秒的 tick 记为慢 tick |
| `lag.allocMB` | `8` | 每秒分配超过多少 MB 记为分配尖峰 |
| `lag.jfr` | `false` | 大卡顿时留一份 JFR 事件记录（`.jfr`） |
| `companion.mode` | `auto` | 崩溃后弹不弹那个独立窗口：`auto` / `always` / `never` |
| `companion.glass` | `true` | 窗口要不要毛玻璃外观。关掉是不透明窗口，远程桌面下更稳 |
| `companion.autoclose` | `0` | 窗口开多久自己关（秒），0 = 不关 |
| `dump.enabled` | `false` | 内存转储总开关 |
| `dump.level` | `game` | `threads` / `game` / `full` 三档 |
| `dump.format` | `minidump` | `minidump` / `heap` / `both` |
| `dump.keep` | `5` | 留几份，旧的成组删掉 |
| `dump.on_crash` / `on_gc_leak` / `on_request` | `true` / `true` / `true` | 三个触发条件 |
| `dump.large_mb` | `1000` | 预计超过多少 MB 时先提醒一句 |
| `report.onExit` | `true` | 退出时写一份这一场的报告 |
| `report.minSeverity` | `warn` | 低于这个级别的问题不写进报告 |
| `rules.enabled` | `true` | 规则库开关 |
| `rules.dir` | `config/oba/rules` | 规则库目录 |
| `rules.attribution` | `true` | 归因前先过头规则库：`skip` 丢噪音行、`mask` 抹路径和数字 |
| `api.enabled` | `true` | 是否接受别的模组通过接口报上来的问题 |
| `api.maxReports` | `200` | 一场最多收多少条 |

命令行参数优先于文件：`-Doba.dump.level=full`、`-Doba.lag.mode=wall`、`-Doba.companion.glass=false`
都只覆盖当前这一场，不改文件。旧的 `OBADump/dumpconfig` 第一次启动会被自动搬进这个文件，之后只认这里。

## 主动诊断

只读日志有个天然的盲点：JVM 层面的问题（堆太小、GC 选错、死锁、native 崩溃）在日志里往往只有一句
`OutOfMemoryError`，或者干脆什么都没有。所以除了等错误，OBA 还会自己去看：

| 检查 | 看什么 | 什么时候算问题 |
| --- | --- | --- |
| 堆 | `-Xmx` 与当前占用 | 上限 < 1024 MB 记致命，< 2048 MB 记警告；占用 ≥ 90% 记警告 |
| 回收器 | `GarbageCollectorMXBean` 的名字与停顿 | 用 Serial / MarkSweep 记警告；平均停顿 ≥ 200 ms 记警告；Metaspace ≥ 85% 记警告 |
| 死锁 | `ThreadMXBean.findDeadlockedThreads()` | 有环就记致命，连线程和锁一起写出来 |
| 锁等待 | BLOCKED 线程数 | ≥ 8 个记警告 |
| Access Transformer | 每个 jar 的 `META-INF/accesstransformer.cfg` | 两个及以上模组用了 `+f` / `-f`（强制 final）记错误 |
| native 崩溃 | 游戏目录下的 `hs_err_pid*`、`replay_pid*` | 存在就记致命，并摘出 `SIGSEGV` / `# EXCEPTION` 那几行 |
| 重复模组 | 同一个 modId 出现在多个 jar 里 | 记错误 |
| 模组数量 | 索引到的模组数 | ≥ 400 记警告，并提示堆要给够 |

进游戏 120 秒后跑第一次，之后每 10 分钟复查；每次结果写一份 `logs/oba-health-*.txt`，同时挑关键的几行
发到聊天栏。想立刻看一次就敲 `/oba probe`，要落盘敲 `/oba probe save`，命令行是 `oba probe`。

**关于 AT 冲突**：这是 1.21 之后常见的一类启动失败。NeoForge 会把所有模组的 AT 合到一起，如果两个模组
对同一个字段一个写 `public`、一个写 `public+f`，并表时直接抛 `Invalid AT final conflicts`，而普通日志里
看不出是谁——只有启动器日志里的 `Caused by` 会指到 `AccessTransformerList.loadAT`。主动诊断把「哪些 jar
的 AT 用了 `+f`」提前列出来，配合规则 `at.final_conflicts` 就能定位到具体文件。

## 模组接口

模组可以自己把错误告诉 OBA，不用等日志出现一行看不懂的栈。接口在 `dev.oba.api` 包里，没有第三方依赖，
不装 OBA 时是空操作：

```java
ObaApi.failure("mymod", throwable, "载入配方时");
ObaApi.note("mymod", "配置缺失，已退回默认值");
```

完整规范（方法表、五条约定、兼容性）见 [docs/mod-api.md](docs/mod-api.md)。游戏内用 `/oba api` 查看所有
条目，命令行是 `oba api`。

## 规则库文件

规则库是不用重新打包就能加规则的那一层：纯 TSV 文本，放在 `<游戏目录>/config/oba/rules/`，改完
`/oba rules reload` 生效。

| 文件 | 列 | 作用 |
| --- | --- | --- |
| `skip.tsv` | 范围 / 正则 / 原因 | 直接跳过的行（`line`）或消息（`msg`） |
| `dict.tsv` | 原文 / 译文 | 短语级替换，先于规则执行 |
| `rules.tsv` | 正则 / 替换 / id / 说明 | 把一条日志翻成一句人话 |
| `mask.tsv` | 正则 / 替换 | 抹掉坐标、毫秒数这类易变内容 |

处理顺序是 跳过 → 词典 → 规则 → 掩码，先命中先返回。`oba rules translate <日志>` 会把整份日志翻一份
`*.zh.log` 出来，`/oba rules` 看当前加载了多少条。这套文件格式与另一份独立整理的规则库（obalang）一致，
可以直接把它的 TSV 拷进来用。

## 构建

```bash
./gradlew jar            # 打进 dist/
pwsh tools/build-all.ps1 # 全部轨道
```

需要 JDK 17（1.20.1 及 1.20.2~1.20.4 的 Forge）、21（NeoForge 1.20.5+、Forge 1.20.5+）、25（26.2）。Gradle 首次构建要从 `maven.neoforged.net` / `maven.minecraftforge.net` 拉依赖；本机走代理时在 `gradle.properties` 里补 `systemProp.https.proxyHost/Port`。

## 目录结构

```text
engine/main/java/dev/oba/
├── core/     规则、归因、报告、文案
├── mod/      游戏内命令、聊天栏排版、采集器、附属进程拉起
├── cli/      命令行入口
├── companion/ 崩溃后窗口（同一 jar 的第二 JVM）
└── loader/   加载器无关接口
src/loader/{{forge,neoforge,forge262}}/  各轨道的适配实现
versions/<轨道>/                        每条轨道自包含的构建目录
```

## 已知限制

- 崩在 OBA 构造之前（模组发现、依赖校验就失败）既没有窗口也没有报告。下一次启动才会从 `crash-reports/` 补读。
- 归因靠栈帧和规则，逻辑层抖出来的一句「NPE」如果四个帧全落在 Minecraft 自己的代码里，只能给建议，指不到模组。
- 看门狗依赖 tick 事件：`ServerTickEvent$Post` 与 `TickEvent$ServerTickEvent` 两个类名都探不到时，会在日志里打一行告警并停用卡死检测，其余功能照常。九条轨道目前都探到了。
- 26.1.2 与 26.3 的 Forge、以及所有 Fabric 轨道本机没出包，原因写在各自目录的 README 里。
- 服务端加载的是 NeoForge 26.2 自带的一串 appender 报错（netty 找不到 kqueue/epoll 原生库），OBA 不会把它算成崩溃，但它会出现在日志里。

## 许可

GPL-3.0-only。

界面字体用的是 **有爱魔兽圆体**（作者：水韬 / 有爱分享，许可允许商用），随 jar 一起分发两个字重：低缩放的屏上用 Medium，125% 以上的屏上用 Bold。谢谢作者把这么一套中文字体免费放出来。

其余致谢见 `LICENSE` 与仓库提交历史。
"""
