// 中英文文案表，报告和命令行里的每一句话都从这里取。
package dev.oba.core;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class Lang {

    public static final String EN = "en";
    public static final String ZH = "zh";

    private static volatile String language = detect();
    // 玩家在游戏里选的语言。引擎读不到游戏设置，所以由 Mod 主动推进来；
    // 它优先于 JVM 区域，毕竟是玩家自己选的
    private static volatile String gameLanguage;

    private static final Map<String, String[]> MESSAGES = new LinkedHashMap<>();

    private Lang() {
    }

    // 按语言标签判断用哪套文案，比如 zh_cn、en_us、zh
    public static String detect(String tag) {
        if (tag == null || tag.isBlank()) {
            return detect();
        }
        String t = tag.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        return t.startsWith("zh") ? ZH : EN;
    }

    public static String detect() {
        String forced = System.getProperty("oba.lang");
        if (forced == null || forced.isBlank()) {
            forced = System.getenv("OBA_LANG");
        }
        if (forced != null && !forced.isBlank()) {
            return detect(forced);
        }
        String tag = System.getProperty("user.language", EN);
        return detect(tag);
    }

    public static String language() {
        return language;
    }

    // 强制指定语言，比如来自 --lang
    public static void setLanguage(String tag) {
        language = detect(tag);
    }

    // 游戏内 Mod 知道玩家语言后调这个。传 null 就撤销覆盖，回到 JVM 区域
    public static void setGameLanguage(String tag) {
        gameLanguage = (tag == null || tag.isBlank()) ? null : detect(tag);
        language = gameLanguage != null ? gameLanguage : detect();
    }

    public static String gameLanguage() {
        return gameLanguage;
    }

    // 当前输出中文时为真
    public static boolean isChinese() {
        return ZH.equals(language);
    }

    public record Ref(String key, Object... args) {
        // 按当前语言把嵌套的那条消息渲染出来
        public String resolve() {
            return Lang.get(key, args);
        }
    }

    // 把一条嵌套消息包起来，留到渲染时再解析
    public static Ref ref(String key, Object... args) {
        return new Ref(key, args);
    }

    // 按当前语言取一条文案。{0}、{1} 会被 args 依次替换。
    // 键不存在时直接返回键名而不抛异常：一个标签写错不该让整次诊断挂掉
    public static String get(String key, Object... args) {
        String[] entry = MESSAGES.get(key);
        String raw;
        if (entry == null) {
            raw = key;
        } else {
            raw = ZH.equals(language) ? entry[1] : entry[0];
        }
        if (args.length == 0) {
            return raw;
        }
        String out = raw;
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            String value = arg instanceof Ref nested ? nested.resolve() : String.valueOf(arg);
            out = out.replace("{" + i + "}", value);
        }
        return out;
    }

    // get 的简写
    public static String t(String key, Object... args) {
        return get(key, args);
    }

    // 所有已定义的键，测试用它查漏
    public static java.util.Set<String> keys() {
        return java.util.Collections.unmodifiableSet(MESSAGES.keySet());
    }

    private static void put(String key, String en, String zh) {
        MESSAGES.put(key, new String[]{en, zh});
    }

    static {
        // 报告骨架
        put("report.title.diagnosis", "One BUG Among Us - Diagnosis", "One BUG Among Us —— 诊断报告");
        put("report.title.inventory", "One BUG Among Us - Mod Inventory", "One BUG Among Us —— 模组清单");
        put("report.title.runtime", "One BUG Among Us - Live Diagnosis", "One BUG Among Us —— 运行时诊断");
        put("report.title.threads", "One BUG Among Us - Thread Analysis", "One BUG Among Us —— 线程归属分析");
        put("report.title.stall", "One BUG Among Us - Stall Diagnosis", "One BUG Among Us —— 卡死诊断");
        put("report.title.log", "One BUG Among Us - Log Diagnosis", "One BUG Among Us —— 日志诊断");
        put("report.subject.modsDir", "mods directory", "mods 目录");
        put("report.subject.gameLog", "game log (last {0} lines)", "游戏运行日志（最近 {0} 行）");
        put("report.subject.gameLogAndCrash", "game log + this run's crash report ({0} lines)", "游戏运行日志 + 本次崩溃报告（{0} 行）");

        put("label.generatedAt", "Generated", "生成时间");
        put("header.tagline", "read-only crash diagnosis", "只读报错诊断");
        put("tick.adapterFailed",
                "Could not hook the server tick event on this version; freeze detection by tick gap is off, everything else still works: {0}",
                "在这个版本上没能挂上服务器 tick 事件；靠 tick 间隔判断卡死的功能会停用，其余照常：{0}");
        put("status.tickFlavour", "tick event", "tick 事件");
        put("mod.clientReadyFailed", "could not read the client language: {0}",
                "读取客户端语言失败：{0}");
        put("mod.exitHookFailed", "exit hook failed (the report may not have been written): {0}",
                "退出钩子执行失败（报告可能没写出来）：{0}");
        put("label.subject", "Analysed", "分析对象");
        put("label.size", "Document", "文档规模");
        put("label.size.value", "{0} lines, {1} frames ({2} attributed to mods)",
                "{0} 行，{1} 个栈帧（其中 {2} 个归属到模组）");
        put("label.scanned", "Scanned", "已扫描");
        put("label.scanned.value", "{0} mod files, {1} classes indexed",
                "{0} 个模组文件，索引 {1} 个类");
        put("label.policy", "Policy", "策略");
        put("label.policy.value", "read only - no file is modified, disabled or deleted",
                "只读诊断，不会修改 / 禁用 / 删除任何文件");

        put("section.verdict", "Verdict", "结论");
        put("section.suspects", "Suspects by confidence", "可疑模组排序");
        put("section.detail", "Detail #{0}", "详情 #{0}");
        put("section.issues", "Findings", "问题清单");
        put("section.issues.sorted", "Findings (most severe first)", "问题清单（按严重程度排序）");
        put("section.mcreator", "Mods generated by MCreator", "MCreator 生成的模组");
        put("section.unmatched", "Packages that could not be attributed", "无法归属的包");
        put("section.unmatched.hint", "probably libraries or coremods outside the mods folder",
                "可能是不在 mods 目录里的库或核心模组");

        // 事故时间线
        put("section.timeline", "Incident timeline", "事故时间线");
        put("section.timeline.hint", "most recent event first", "最近发生的排在最前面");
        put("timeline.columns", "time         mod                what happened",
                "时间         模组               发生了什么");
        put("timeline.col.time", "time", "时间");
        put("timeline.col.mod", "mod", "模组");
        put("timeline.col.event", "what happened", "发生了什么");
        put("timeline.more", "... and {0} earlier events", "…… 另有 {0} 条更早的事件");
        put("timeline.repeated",
                "... plus {0} repeats of the same line (only the first two are listed)",
                "…… 另外还有 {0} 条一模一样的重复记录（只列了前两条）");
        put("timeline.readHint",
                "Read from the top: the first line is what happened last, closest to the failure.",
                "从上往下读：第一行就是最接近崩溃的那一刻。");
        put("timeline.raw", "{0}", "{0}");
        put("timeline.repeated", "(the same line repeated {0} times, folded)", "（同一行重复了 {0} 次，已折叠）");
        put("timeline.none", "nothing worth recording in this window", "这段窗口里没有值得记录的事件");

        // 图形类模组专项：钠 / iris 这一系的分支与组合问题
        put("section.graphics", "Graphics mods", "图形类模组");
        put("section.graphics.hint", "Sodium, Iris and their many forks",
                "钠、iris 及其各分支");
        put("gfx.col.mod", "mod", "模组");
        put("gfx.col.family", "family", "所属族");
        put("gfx.col.loader", "for", "面向");
        put("gfx.col.note", "note", "说明");
        put("gfx.canonical", "upstream", "正统");
        put("gfx.fork", "fork", "分支");
        put("gfx.issue.conflict.title", "Two members of the {0} are installed at once",
                "{0} 同时装了多个互斥分支");
        put("gfx.issue.conflict.advice",
                "{0} are the same renderer under different names, or two copies of one version line. They are mutually exclusive: keep exactly one and remove the rest. Having two is a common cause of a black screen or a crash on the render thread.",
                "{0} 要么是换名字的同一个渲染器，要么是同一个模组的两个版本。它们互斥，只保留其中一个、其余移除。同时装两个是黑屏或者崩在渲染线程的常见原因。");        put("gfx.issue.missing.title", "{0} has no renderer to attach to",
                "{0} 没有可以挂靠的渲染主体");
        put("gfx.issue.missing.advice",
                "{0} is a shader loader with no renderer of its own; it needs {1}. Without it the game usually fails with NoClassDefFoundError before reaching the main menu.",
                "{0} 是光影加载器，自己不带渲染实现，必须配合 {1}。缺了它通常在主菜单之前就抛 NoClassDefFoundError。");
        put("gfx.family.sodium", "Sodium family", "钠系（Sodium）");
        put("gfx.family.iris", "Iris family", "iris 系（光影）");
        put("gfx.family.lithium", "Lithium family", "锂系（Lithium）");
        put("gfx.family.krypton", "Krypton family", "氪系（Krypton）");
        put("gfx.family.phosphor", "Phosphor family", "磷系（Phosphor）");
        put("gfx.note.bridged",
                "Fabric build loaded through Connector; its classes still live in the Fabric packages.",
                "经 Connector 加载的 Fabric 版本，类名仍在 Fabric 那套包名下。");
        put("cli.gfx.issue", "Graphics: {0}", "图形：{0}");
        put("cli.gfx.item", "- {0}", "- {0}");
        put("cli.gfx.advice", "  -> {0}", "  -> {0}");
        put("gfx.role.optimizer", "render optimizer", "渲染优化主体");
        put("gfx.role.shader", "shader loader", "光影加载器");
        put("gfx.role.addon", "add-on", "附加组件");
        put("gfx.role.other", "other optimizer", "其它优化");

        // 游戏内点开某个模组时给的简介
        put("cmd.info.title", "{0}  ({1})", "{0}  （{1}）");
        put("cmd.info.file", "File", "文件");
        put("cmd.info.version", "Version", "版本");
        put("cmd.info.id", "Mod ID", "模组 ID");
        put("cmd.info.classes", "Classes", "类数量");
        put("cmd.info.size", "Size", "文件大小");
        put("cmd.info.sha1", "SHA-1", "SHA-1");
        put("cmd.info.author", "Author", "作者");
        put("cmd.info.license", "License", "许可");
        put("cmd.info.loader", "Loader", "加载器");
        put("cmd.info.mcreator", "Looks MCreator generated ({0} points)", "疑似 MCreator 生成（{0} 分）");
        put("cmd.info.graphics", "Graphics family: {0} ({1})", "图形类模组：{0}（{1}）");
        put("cmd.info.duplicate", "Duplicate: {0} other file(s) declare the same mod ID",
                "重复：另有 {0} 个文件声明了同一个 mod ID");
        put("cmd.info.issues", "Known issues ({0})", "已知问题（{0}）");
        put("cmd.info.none", "No description in this mod's metadata.", "这个模组的元数据里没有写简介。");
        put("cmd.info.hint", "Click a mod name in /oba mods to see this.",
                "在 /oba mods 里点模组名就能看到这些。");
        put("cmd.info.unknown", "No loaded mod with id \"{0}\".", "没有找到 id 为「{0}」的已加载模组。");
        put("cmd.help.info", "show a mod's description and metadata", "查看某个模组的简介与元数据");
        put("cmd.info.tooLong", "... ({0} more lines, see the report file)",
                "…… 还有 {0} 行，见报告文件");

        put("verdict.culprit", "Most likely culprit", "最可能的元凶");
        put("verdict.modFile", "Mod file", "模组文件");
        put("verdict.version", "Version", "版本");
        put("verdict.path", "Full path", "文件路径");
        put("verdict.sha1", "SHA-1", "SHA-1");
        put("verdict.confidence", "Confidence", "可信度");
        put("verdict.location", "Failure location", "出错位置");
        put("verdict.exception", "Exception", "异常");
        put("verdict.mcreatorTrait", "Mod trait", "该模组特征");
        put("verdict.advice", "Next step: move {0} out of the mods folder and start once more to confirm.",
                "建议先处理：把 {0} 移出 mods 目录再启动一次，确认问题是否消失。");
        put("verdict.advice.hint", "(OBA only diagnoses; this step is yours to take)",
                "（OBA 只做诊断，这个操作需要你自己执行）");
        put("verdict.none", "Nothing could be attributed to a specific mod.", "未发现可归属到具体模组的错误。");
        put("verdict.none.hint", "If the game did crash, feed OBA the newest crash report, or run with --watch.",
                "如果游戏确实崩了，请把 crash-reports 里的最新文件喂给 OBA，或使用 --watch 实时监听。");
        put("verdict.onlyRules", "No stack frame belonged to a mod, but {0} rule findings were matched - see below.",
                "没有栈帧能归属到某个模组，但发现了 {0} 条规则命中的问题，见下方「问题清单」。");

        put("detail.file", "File", "文件");
        put("detail.throwables", "Throwables involved", "涉及异常");
        put("detail.locations", "Failure locations (inside this mod)", "出错位置（该模组自己的代码）");
        put("detail.moreFrames", "... {0} more frames belong to this mod", "… 另有 {0} 个栈帧属于该模组");
        put("detail.evidence", "Evidence", "证据链");
        put("detail.frames", "{0} frames", "{0} 帧");
        put("detail.score", "total evidence weight {0}", "证据权重合计 {0}");
        put("detail.line", "line {0}", "第 {0} 行");
        put("detail.matchExact", "exact class match", "精确匹配类名");
        put("detail.matchPackage", "package match {0} ({1}%)", "包名匹配 {0} ({1}%)");
        put("detail.suggest", "Advice: {0}", "建议：{0}");

        put("issue.relatedMod", "Related mod", "关联模组");
        put("issue.relatedFiles", "Related files", "相关文件");

        put("mcreator.score", "score {0} / {1} signals", "{0} 分 / {1} 项特征");
        put("mcreator.note", "These mods are not broken by definition, but they are a common source of crashes; "
                        + "when hunting a problem they are worth testing alone first.",
                "MCreator 生成的模组本身不是错误，但它是崩溃的常见来源之一；如果你在排查问题，这类模组值得优先单独测试。");

        put("note.prefix", "Note: {0}", "注：{0}");
        put("report.header.readonly",
                "Read-only diagnosis. No file was changed, disabled or deleted.",
                "报告内容为只读诊断结果，未对任何文件做出改动。");
        put("footer.readonly", "One BUG Among Us (OBA) - read only diagnosis - no file was changed",
                "One BUG Among Us (OBA) · 只读诊断 · 未对任何文件做出改动");

        // 可信度和严重程度
        put("confidence.certain", "very high", "极高");
        put("confidence.high", "high", "高");
        put("confidence.medium", "medium", "中");
        put("confidence.low", "low", "低");
        put("severity.fatal", "fatal", "致命");
        put("severity.error", "error", "错误");
        put("severity.warn", "warning", "警告");
        put("severity.info", "info", "提示");

        // 规则通用
        put("rule.match.detail", "{0}", "{0}");

        // 规则标题与建议
        put("rule.missing_dependency.title", "Missing required mod", "缺少前置模组");
        put("rule.missing_dependency.advice",
                "Install the mod named above, or switch to a build that does not need it. Do not simply delete the mod that reported the error.",
                "安装提示中缺失的模组，或改用不需要该前置的版本；不要只删除报错的模组，先补齐依赖。");
        put("rule.missing_dependency_generic.title", "Missing mandatory dependency", "缺少必需的前置依赖");
        put("rule.missing_dependency_generic.advice",
                "Install the mod ids listed below; the version range has to match as well.",
                "按下面列出的 modId 补齐前置模组，版本范围也要匹配。");
        put("rule.incompatible_mod.title", "Incompatible mods", "模组互斥");
        put("rule.incompatible_mod.advice", "The two mods declare each other incompatible; only one can stay.",
                "两个模组声明了互斥关系，只能保留其中一个。");
        put("rule.dependency_version.title", "Dependency version mismatch", "前置模组版本不匹配");
        put("rule.dependency_version.advice", "Upgrade or downgrade the dependency into the required range.",
                "把前置模组升级/降级到要求的版本区间。");
        put("rule.duplicate_mod.title", "The same modId is loaded twice", "同一个 modId 被重复加载");
        put("rule.duplicate_mod.advice",
                "Two files provide this mod (often a Forge and a NeoForge build, or an old copy that was never deleted). Keep one.",
                "mods 目录里存在同一模组的两个文件（常见于同时放了 Forge 与 NeoForge 版本，或旧版本没删）。只保留一个。");
        put("rule.duplicate_mod.advice.short", "Delete the duplicate mod file so only one version remains.",
                "删除 mods 目录中重复的模组文件，只保留一个版本。");
        put("rule.mixin_apply.title", "Mixin injection failed", "Mixin 注入失败");
        put("rule.mixin_apply.advice",
                "The mixin conflicts with another mod or with this game version. Usually two mods patch the same class.",
                "该模组的 Mixin 与其它模组或游戏版本冲突。通常是两个模组修改了同一个类，或该模组与当前游戏版本不匹配。");
        put("rule.mixin_apply_alt.advice",
                "Check that the mod matches this game version, and whether another mod patches the same class.",
                "该模组的 Mixin 无法应用，请核对它是否与当前游戏版本匹配，以及是否有另一个模组改了同一个类。");
        put("rule.mixin_apply_alt.title", "Mixin injection failed", "Mixin 注入失败");
        put("rule.mixin_config.title", "Mixin configuration failed to load", "Mixin 配置加载失败");
        put("rule.mixin_config.advice",
                "The mixin config itself is bad (syntax error, or a target class that does not exist). Needs a fix or a different build from the author.",
                "Mixin 配置文件本身有问题（语法错误或目标类不存在），需要该模组作者修复或换版本。");
        put("rule.mixin_transform.title", "Mixin transformation threw", "Mixin 变换阶段异常");
        put("rule.mixin_transform.advice",
                "Two mods stepping on each other, or a mod built for another game version. Look at the first mod-owned class in the trace.",
                "Mixin 处理类时抛异常，绝大多数是两个模组冲突或模组与游戏版本不匹配。看下方堆栈里第一个属于某个模组的类。");
        put("rule.noclassdef.title", "Class not found (missing or mismatched dependency)", "类找不到（依赖缺失或版本不匹配）");
        put("rule.noclassdef.advice",
                "Something references a class that is not there: a missing prerequisite, a wrong dependency version, or a library the author forgot to bundle.",
                "有模组引用了不存在的类：可能是缺少前置、前置版本不对，或作者打包时漏了库。");
        put("rule.classnotfound.title", "Class not found (missing dependency)", "类找不到（依赖缺失）");
        put("rule.classnotfound.advice", "The mod or library providing that class is not installed.",
                "缺少提供该类的模组或库，通常是前置没装。");
        put("rule.nosuchmethod.title", "Method not found (mod built for another version)", "方法不存在（模组与游戏/前置版本不匹配）");
        put("rule.nosuchmethod.advice",
                "The mod at the top of the trace calls a member that no longer exists in the library it depends on. Update that mod, or roll the library back to the version it was built against; removing the library breaks everything that uses it.",
                "栈顶那个模组引用了前置里已经不存在的成员。要动的是这个模组（更新，或者把前置退回它编译时的版本）——把前置移出去，依赖它的一整串模组都会跟着坏。");
        put("rule.nosuchfield.title", "Field not found (version mismatch)", "字段不存在（模组与游戏/前置版本不匹配）");
        put("rule.nosuchfield.advice",
                "Same as the method case: the mod reading the field was built against another version of the library that owns it.",
                "同「方法不存在」：读字段的模组是按另一个版本的前置编译的，改的是读的那一方。");
        put("rule.registry_missing.title", "Missing registry entries", "注册表缺少条目");
        put("rule.registry_missing.advice",
                "A mod references a block or item that is not registered. Often a mod was removed while a save still mentions it, or load order is off.",
                "某个模组引用了未注册的方块/物品。多为模组被移除但存档仍在引用，或模组加载顺序问题。");
        put("rule.registry_duplicate.title", "Registry conflict", "注册冲突");
        put("rule.registry_duplicate.advice", "Two mods registered the same id; that is a conflict between them.",
                "两个模组注册了相同的 ID，属于模组之间的冲突。");
        put("rule.datapack.title", "Data pack failed to load", "数据包加载失败");
        put("rule.datapack.advice",
                "A mod ships data files that are malformed or from another version. The JSON error right after it names the file.",
                "某个模组自带的数据文件格式错误或版本不匹配。查看紧随其后的 JSON 解析报错可定位到具体模组。");
        put("rule.resourcepack.title", "Resource pack failed to load", "资源包加载失败");
        put("rule.resourcepack.advice", "A pack or mod asset is broken; usually harmless for startup.",
                "资源包或模组素材有问题，通常不影响启动。");
        put("rule.jarjar.title", "Bundled library missing", "内嵌库缺失");
        put("rule.jarjar.advice",
                "A jar-in-jar library is gone, so the file was edited or the download is incomplete. Download it again.",
                "模组内嵌的 jar-in-jar 库丢失，说明该 jar 被改动过或下载不完整。重新下载该模组。");
        put("rule.corruptjar.title", "Mod file is corrupt", "模组文件损坏");
        put("rule.corruptjar.advice", "The jar is incomplete or damaged. Downloading it again fixes this.",
                "jar 文件下载不完整或已损坏。重新下载对应的模组文件即可。");
        put("rule.mixinextras.title", "MixinExtras out of date", "MixinExtras 版本过低");
        put("rule.mixinextras.advice", "Update NeoForge, or drop the mod that ships the old MixinExtras.",
                "升级 NeoForge 或安装了旧版 MixinExtras 的模组。");
        put("rule.oom.title", "Out of memory", "内存不足");
        put("rule.oom.advice", "Raise -Xmx (6G or more for a big pack) or load fewer mods.",
                "调高分配给游戏的 -Xmx（整合包建议 6G 以上），或减少同时加载的模组。");
        put("rule.watchdog.title", "Server frozen (a single tick took too long)", "服务器卡死（单刻耗时过长）");
        put("rule.watchdog.advice",
                "Look at the dumped thread stack: the mod in it is where it hung. OBA attributes this automatically.",
                "看下面被 dump 的线程堆栈：堆栈里出现的模组就是卡住的位置。OBA 会自动对此类卡死做归属分析。");
        put("rule.opengl.title", "Graphics driver / OpenGL problem", "图形驱动/OpenGL 问题");
        put("rule.opengl.advice", "Update the GPU driver, and check whether a mod touched the render pipeline.",
                "更新显卡驱动，或检查是否有模组改动了渲染管线。");

        // 存档/地图自己坏掉的一类，以及服务端装了仅客户端模组的一类。
        // 这两类最容易把人引到错的方向：前者换遍模组也没用，后者看着像普通的依赖缺失
        put("rule.world_entity.title", "An entity in the save is broken", "存档里的实体坏了");
        put("rule.world_entity.advice",
                "It crashes while ticking one entity, so the broken data sits in the save rather than in the mod reading it. "
                        + "If the log gives the entity type and its position, delete that entity with a command or an NBT editor. "
                        + "Dropping the mod that owns the entity also lets the world load again, at the price of its blocks turning into air.",
                "崩在「某个实体 tick」这一步，坏的是存档里那条实体数据，不是读它的模组。"
                        + "日志里要是给出了实体类型和坐标，用命令或 NBT 编辑器把这条实体删掉即可。"
                        + "临时去掉拥有该实体的模组也能重新进世界，代价是它加进来的方块会变成空气。");
        put("rule.world_block_entity.title", "A block entity in the save is broken", "存档里的方块实体坏了");
        put("rule.world_block_entity.advice",
                "Chests, machines, spawners and signs keep their contents in a block entity. One of them holds data this game "
                        + "version cannot read, and the chunk will keep crashing until that block is replaced. Break it in creative "
                        + "with the block entity removed, or edit the chunk with an external tool.",
                "箱子、机器、刷怪笼、告示牌这些方块的内容都放在方块实体里。其中有一个存了当前版本读不懂的数据，"
                        + "只要这个方块还在，它所在的区块就会一直崩。创造模式下把这个方块打掉（连同里面的数据），"
                        + "或者用外部工具改这一块区块。");
        put("rule.world_chunk.title", "A chunk in the save cannot be read", "存档里的区块读不出来");
        put("rule.world_chunk.advice",
                "One region file is damaged or was written by a different version. Restore that .mca file from a backup, "
                        + "or delete it so the game regenerates the area (everything built there is lost).",
                "某一个 region 文件坏了，或者是别的版本写的。从备份里把对应的 .mca 文件换回来，"
                        + "或者删掉它让游戏重新生成那片地形（那里建过的东西会丢）。");
        put("rule.world_dataversion.title", "The save comes from a newer game version", "存档来自更新的游戏版本");
        put("rule.world_dataversion.advice",
                "Minecraft cannot open a save written by a newer version. Use the version that wrote it, or start from a backup "
                        + "made before the upgrade. Back-porting the save is not something a mod can do.",
                "游戏打不开比自己新的版本写出来的存档。要么换回写它的那个版本，要么找升级之前的备份。"
                        + "把存档降级不是模组能做到的事。");
        put("rule.world_entity_data.title", "Saved entity or container data is malformed", "存档里的实体/容器数据不合法");
        put("rule.world_entity_data.advice",
                "The NBT of an entity, a container or an item stack does not match what this version expects. "
                        + "It usually comes from a mod that was removed or downgraded; the log line right after the error names the entry.",
                "实体、容器或物品堆的 NBT 和当前版本对不上。多数是某个模组被移除或降级过；"
                        + "紧跟在报错后面的那行日志会点名具体是哪一条。");
        put("rule.world_level_load.title", "The world refuses to load", "世界加载不起来");
        put("rule.world_level_load.advice",
                "The save references data packs or mods that are not installed, so the level cannot be built. "
                        + "Open it once in safe mode (vanilla data packs only) to get in, then reinstall the missing mods before playing on.",
                "存档引用了没装的数据包或模组，导致世界搭不起来。先用安全模式（只加载原版数据包）进一次，"
                        + "再把缺的模组装回去，别就这么玩下去。");
        put("rule.server_client_class.title", "A client-only mod is loaded on a server", "服务端装了仅客户端模组");
        put("rule.server_client_class.advice",
                "net.minecraft.client.* only exists in the client jar, so a dedicated server cannot load a mod that touches it. "
                        + "Remove that mod from the server's mods folder (keep it on clients), or ask its author for a server-safe build. "
                        + "The class named in the error belongs to the mod that must come out.",
                "net.minecraft.client.* 这些类只在客户端 jar 里有，服务端碰到它们的模组一定起不来。"
                        + "把这个模组从服务端的 mods 目录里拿掉（客户端继续留着），或者等作者发一个服务端能用的版本。"
                        + "报错里点到的那个类属于哪个模组，就拿掉哪个。");
        put("rule.loader_invalid_modfile.title", "The loader refused a mod file", "加载器拒收了一个模组文件");
        put("rule.loader_invalid_modfile.advice",
                "One bad jar makes the whole mods folder fail to load, so the game starts with no mods at all. "
                        + "The jar named in the line is almost always built for a newer loader line than the one you run "
                        + "(a 1.20.4 build on 1.20.2~1.20.3, for example: those still require the mandatory field in [[dependencies]]). "
                        + "Take that single jar out, or swap it for a build matching your game version, and start again.",
                "一个坏 jar 会让整个 mods 目录都不被加载，所以游戏起来时一个模组都没有。"
                        + "日志里点名的那个 jar，基本都比你正在跑的加载器版本新（比如拿 1.20.4 编译的包装到 1.20.2~1.20.3 上——"
                        + "这两个版本的 [[dependencies]] 还要求 mandatory 字段）。把它单独拿走，或者换成对应游戏版本的构建，再启动一次。");

        // 图形类模组专项规则。钠 / iris 这一系出问题的样子和普通模组不一样
        put("rule.shader_compile.title", "Shader failed to compile", "着色器编译失败");
        put("rule.shader_compile.advice",
                "The shader pack does not match this Iris/Sodium build, or the driver rejected the GLSL. Try the pack on its own first, then update the graphics driver.",
                "光影包和当前的 iris/钠版本对不上，或者驱动拒绝了这段 GLSL。先把光影包单独试一次，再考虑更新显卡驱动。");
        put("rule.shader_pack.title", "Shader pack failed to load", "光影包加载失败");
        put("rule.shader_pack.advice",
                "The pack is incomplete, is built for another Minecraft version, or needs an option the loader does not provide.",
                "光影包不完整、是按别的游戏版本做的，或者用到了当前加载器没有提供的选项。");
        put("rule.sampler.title", "A shader sampler is missing", "着色器缺少采样器");
        put("rule.sampler.advice",
                "Almost always a shader pack written for a different Iris version. Normally harmless, but it means the pack is not fully supported.",
                "基本都是光影包按别的 iris 版本写的。通常无害，但说明这个包没有被完整支持。");
        put("rule.framebuffer.title", "Framebuffer incomplete", "帧缓冲不完整");
        put("rule.framebuffer.advice",
                "A render target could not be created, which is usually a graphics mod ordering problem or a driver limit. Black screens and missing world rendering follow from this.",
                "创建渲染目标失败，通常是图形模组之间的加载顺序问题，或者撞上了驱动限制。接着往往就是黑屏、世界渲染不出来。");
        put("rule.gfxmixin.title", "Mods are modifying each other's render classes", "模组之间在改对方的渲染类");
        put("rule.gfxmixin.advice",
                "Mods patching another graphics mod's internals is the usual source of visual glitches and render-thread crashes. Keep only one member of each family and its own add-ons.",
                "一个模组去改另一个图形模组的内部实现，是画面异常和渲染线程崩溃的常见来源。每一族只留一个分支，附加组件也要配同一支。");
        put("rule.gfxdriver.title", "Graphics driver too old", "显卡驱动过旧");
        put("rule.gfxdriver.advice",
                "Update the GPU driver. Sodium and Iris need a reasonably modern OpenGL 4.5 driver.",
                "更新显卡驱动。钠和 iris 需要比较新的 OpenGL 4.5 驱动。");
        put("rule.glfw.title", "GLFW could not start", "GLFW 起不来");
        put("rule.glfw.advice",
                "The game could not create a window or a GL context at all. This happens before mods load, so it is a driver or launcher problem rather than a mod one.",
                "游戏连窗口或 GL 上下文都建不出来。这一步发生在模组加载之前，所以是驱动或启动器的问题，不是模组的问题。");
        put("rule.gfxctx.title", "Graphics context lost", "图形上下文丢失");
        put("rule.gfxctx.advice",
                "The driver reset the device, usually from a GPU hang. Reduce shader settings, lower render distance, and check for driver updates.",
                "驱动重置了设备，通常是 GPU 挂住了。降低光影设置和渲染距离，再看看有没有驱动更新。");
        put("rule.gfxfamily.title", "Two members of the same graphics family", "同一图形族装了多个分支");
        put("rule.gfxfamily.advice",
                "Sodium, Rubidium, Embeddium and Xenon are the same renderer under different names, and so are Iris, Oculus and NeOculus. Keep exactly one of each.",
                "钠、铷、Embeddium、Xenon 换名字但干的是同一件事，iris、Oculus、NeOculus 同理。每一族只保留一个。");
        put("rule.modload.title", "Mod failed to load", "模组加载失败");
        put("rule.modload.advice", "A mod threw while being constructed; the stack below names the class and line.",
                "有个模组在构造阶段抛出了异常，看下面的堆栈即可定位到具体类和行号。");
        put("rule.modconstruct.title", "Mod construction failed", "模组实例化失败");
        put("rule.modconstruct.advice", "The mod threw inside its own constructor, which almost always means it does not match this game version.",
                "模组的构造函数里抛了异常，绝大多数情况是该模组与当前游戏版本不兼容。");

        // Sinytra Connector：在 NeoForge 上跑 Fabric 模组的桥
        put("rule.connector.title", "Sinytra Connector failed", "Sinytra Connector 出错");
        put("rule.connector.advice",
                "Connector bridges Fabric mods onto NeoForge. Check the Connector and Fabric API versions, and whether the Fabric mod in the trace supports this Minecraft version.",
                "Connector 负责让 Fabric 模组跑在 NeoForge 上。先核对 Connector 与 Fabric API 的版本，再看堆栈里那个 Fabric 模组是否支持当前游戏版本。");
        put("rule.connector_missing.title", "Fabric mod required by Connector is absent", "Connector 需要的 Fabric 模组缺失");
        put("rule.connector_missing.advice",
                "Install the Fabric mod named above, or remove the mod that depends on it.",
                "装上提示里缺失的那个 Fabric 模组，或者把依赖它的模组拿掉。");
        put("rule.connector_intermediary.title", "Intermediary names leaked into the log", "日志里出现了 Intermediary 名称");
        put("rule.connector_intermediary.advice",
                "Names like class_1234 come from Fabric's intermediary mappings. Usually a Fabric mod was loaded without Connector remapping it, or it was built for a different Minecraft version.",
                "class_1234 这类名字来自 Fabric 的 intermediary 映射。通常是某个 Fabric 模组没经过 Connector 重映射就被加载了，也可能是它按别的游戏版本编译的。");

        put("fabric.bridged", "Fabric mod, loaded through Sinytra Connector", "Fabric 模组，经 Sinytra Connector 加载");
        put("fabric.native", "Fabric mod (needs Sinytra Connector on NeoForge)", "Fabric 模组（在 NeoForge 上需要 Sinytra Connector）");
        put("note.connectorPresent",
                "Sinytra Connector is installed, so Fabric mods show up here under their own jars. Attribution works the same way, but a Fabric mod's class names may have been remapped.",
                "检测到 Sinytra Connector，报告里的 Fabric 模组会以各自的 jar 出现。归属方式不变，但 Fabric 模组的类名可能经过重映射。");

        put("note.manualCrash",
                "This is a debug crash you triggered yourself with F3+C. Nothing is broken, so there is no mod to blame; the trace is all vanilla and loader frames.",
                "这是你自己按 F3+C 触发的调试崩溃，不是模组出错，没有元凶可找——堆栈里全是原版和加载器的帧。");

        put("note.missingMember",
                "A class, method or field that {1} calls no longer exists in {0}. The usual cause is a version mismatch: {1} was built against an older or newer build of {0}. Update {1}, or put {0} back to the version {1} was built against. Removing {0} does not fix this - it takes down everything that depends on it.",
                "{1} 调用的类/方法/字段在 {0} 里已经不存在了，这是版本对不上：{1} 是按另一个版本的 {0} 编译的。要动的是 {1}（更新它），或者把 {0} 退回到 {1} 编译时的版本；把 {0} 移出去修不好这个崩溃，只会连带弄坏依赖它的一堆模组。");
        put("note.missingMember.unknown",
                "The missing class, method or field is called from {0}, so {0} is the build that does not match this game or dependency version.",
                "缺失的类/方法/字段是从 {0} 里调用的，对不上当前游戏或前置版本的是这个模组。");

        put("rule.manualcrash.title", "Debug crash triggered manually (F3+C)", "手动触发的调试崩溃（F3+C）");
        put("rule.manualcrash.advice",
                "You pressed F3+C yourself. This report is what the game produced on purpose, not a fault.",
                "是你自己按的 F3+C。这份报告是游戏按你的要求生成的，不是故障。");

        // 退出时发现的、本次运行新产生的崩溃报告
        put("report.crashFound", "Found a crash report written during this session: {0}",
                "发现本次运行期间产生的崩溃报告：{0}");
        put("report.crashFailed", "Could not read the crash report {0}: {1}",
                "读不了崩溃报告 {0}：{1}");
        put("report.reason.newCrash", "A new crash report appeared during this session",
                "本次运行期间出现了新的崩溃报告");

        // 写进 logs 目录的报告
        put("report.reason.crash", "Triggered by a captured error", "由捕获到的错误触发");
        put("report.reason.shutdown", "Written when the game exited", "游戏退出时写入");
        put("report.reason.manual", "Requested from the in-game command", "游戏内命令触发");
        put("report.written", "Report written to {0}", "报告已写入 {0}");
        put("report.writeFailed", "Could not write the report: {0}", "报告写入失败: {0}");
        put("mod.reportFolder", "Diagnosis reports go to {0}",
                "诊断报告会写到 {0}");
        put("mod.disabledByConfig", "OBA is switched off in config/oba/oba.properties (enabled=false)",
                "配置里把 OBA 关掉了（config/oba/oba.properties 的 enabled=false）");
        put("mod.initFailed", "OBA could not start up on this version and will stay quiet: {0}",
                "OBA 在这个版本上没能启动，之后会保持安静：{0}");
        put("mod.registerFailed", "Could not register {0}, that part is disabled: {1}",
                "{0} 注册失败，对应的功能已停用：{1}");
        put("cmd.failed", "/oba {0} failed: {1}", "/oba {0} 执行失败：{1}");
        put("report.triggered", "Report saved after a captured error: {0}",
                "捕获到错误后已保存报告: {0}");

        // MCreator 特征
        put("mc.package", "Classes live under MCreator's default package: {0}",
                "类位于 MCreator 默认包名下：{0}");
        put("mc.procedures", "Has a procedures package (MCreator compiles each visual procedure into a class)",
                "包含 procedures 包（MCreator 把每个可视化“过程/流程”编译成一个类）");
        put("mc.modelement", "Has {0} *ModElement classes (MCreator's mod element registration)",
                "包含 {0} 个 *ModElement 类（MCreator 的“模组元素”注册代码）");
        put("mc.variables", "Has a variables package (MCreator's global variable system)",
                "包含 variables 包（MCreator 的全局变量系统）");
        put("mc.models", "Has {0} *Model/*Renderer classes (auto-generated entity or armour models)",
                "包含 {0} 个 *Model/*Renderer 类（MCreator 自动生成的实体/盔甲模型）");
        put("mc.registry", "Has consolidated registry classes such as ModItems/ModBlocks/ModEntities",
                "包含 ModItems/ModBlocks/ModEntities 之类的集中注册类（MCreator 生成风格）");
        put("mc.metadata", "The mod metadata mentions \"mcreator\" (name, description, author or link)",
                "neoforge.mods.toml 的元数据中出现 \"mcreator\"（名称/描述/作者/链接）");
        put("mc.filename", "The file name itself contains \"mcreator\"", "文件名本身包含 \"mcreator\"");
        put("mc.structure", "Resource layout matches a MCreator export (models paired with procedure classes)",
                "资源目录结构符合 MCreator 导出布局（models/item 与 procedures 同名成对出现）");
        put("mc.banner", "A resource file carries the MCreator banner: {0}",
                "资源文件中带有 MCreator 生成标记：{0}");
        put("mc.banner.mark", "_mcreator_ marker", "_mcreator_ 标记");
        put("mc.generatorVersion", "A resource records the generator version: {0}",
                "资源中记录了生成器版本：{0}");

        // 分析说明与证据
        put("evidence.frame.root", "a frame in the root cause chain belongs to this mod: {0}",
                "根因异常链中存在属于该模组的栈帧：{0}");
        put("evidence.frame.outer", "a frame in an outer exception chain belongs to this mod: {0}",
                "上层异常链中存在属于该模组的栈帧：{0}");
        put("evidence.frame.caller",
                "this mod is where the missing member is called from (top of the trace): {0}",
                "该模组是调用缺失成员的那一方（栈顶位置）：{0}");
        put("evidence.missingProvider",
                "the missing member is declared in {0}; {1} was built against another version of it",
                "缺失的成员声明在 {0} 里，{1} 是按另一个版本编译的");
        put("evidence.rule", "matched rule \"{0}\": {1}", "命中规则「{0}」：{1}");
        put("evidence.mention", "the log text mentions this mod's id \"{0}\"",
                "日志文本中出现了该模组的 modId「{0}」");
        put("evidence.mcreator", "flagged as MCreator generated ({0} signals)",
                "该模组被识别为 MCreator 生成（{0} 项特征）");
        put("evidence.thread", "{0} thread \"{1}\" ({2}) was executing this mod's code: {3}",
                "{0}线程 \"{1}\"（{2}）正在执行该模组的代码：{3}");
        put("evidence.thread.primary", "stalled ", "卡死");
        put("evidence.thread.other", "", "");

        put("note.thread.nothingStuck",
            "No thread is blocked or stuck; the game is simply running. Nothing is blamed.",
            "没有线程处于阻塞或卡住状态——游戏正在正常运行，这次不点名任何模组。");
    put("note.stall.notException", "A freeze does not throw, so this says who was running at the time, not who is certainly at fault. "
                        + "The mod at the top of that stack is the first thing to test.",
                "卡死（一次 tick 长时间未完成）不会抛出异常，因此这里给出的是「当时正在执行谁」的推断，而不是确定的错误来源。"
                        + "栈顶属于哪个模组，那个模组就是首要排查对象。");
        put("note.thread.empty", "No thread could be parsed; this does not look like a standard thread dump.",
                "没有从输入中解析出任何线程，可能不是标准线程转储格式。");
        put("note.thread.summary", "Stalled thread \"{0}\" in state {1}", "线程 \"{0}\" 停在状态 {1}");
        put("note.scanError", "Problem while reading a mod", "读取模组时出现问题");
        put("note.scanError.advice", "The file may be corrupt or locked by another process; downloading it again usually helps.",
                "该文件可能损坏或被占用；重新下载可解决。");

        put("inventory.duplicate.title", "Duplicate modId: {0}", "重复的 modId：{0}");
        put("inventory.duplicate.advice",
                "Keep one file and move the rest out of the mods folder (OBA will not touch them).",
                "只保留一个文件，其余移出 mods 目录（OBA 不会替你改动）。");
        put("inventory.duplicate.detail", "These files all declare the modId {0}: {1}",
                "以下文件都声明了 modId {0}：{1}");

        // 命令行文案
        put("cli.usage", "usage", "用法");
        put("cli.analyze", "analyse a log or crash report and name the failing mod",
                "分析日志/崩溃报告，锁定出错的模组与位置");
        put("cli.mods", "list the mods folder and check for common problems",
                "列出 mods 目录内容并检查常见问题");
        put("cli.mcreator", "only run the MCreator detection", "只做 MCreator 生成模组的识别");
        put("cli.watch", "follow the log and report problems as they happen",
                "实时监听日志，边跑边报错");
        put("cli.threads", "analyse a thread dump (freeze hunting)", "分析线程转储（卡死排查）");
        put("cli.help", "show this help", "显示本帮助");
        put("cli.autoSelected", "No file given, using: {0}", "未指定文件，自动选择: {0}");
        put("cli.noGameDir", "Could not locate the game directory; pass a log file or --game-dir.",
                "无法自动定位游戏目录，请显式指定日志文件或使用 --game-dir。");
        put("cli.noLogs", "No crash reports or logs/latest.log under {0}.", "在 {0} 下没有找到 crash-reports 或 logs/latest.log。");
        put("cli.noMods", "No mods found. Use --mods-dir to point at a mods folder.",
                "没有扫描到任何模组。用 --mods-dir 指定 mods 目录。");
        put("cli.fileMissing", "File does not exist: {0}", "文件不存在: {0}");
        put("cli.badArg", "Bad argument: {0}", "参数错误: {0}");
        put("cli.unknownCommand", "Unknown command: {0}", "未知命令: {0}");
        put("cli.readFailed", "Read failed: {0}", "读取失败: {0}");
        put("cli.internalError", "Internal error: {0}", "内部错误: {0}");
        put("cli.reportWritten", "Report written to {0}", "报告已写入 {0}");
        put("cli.usage.readonly", "This tool only reads files - it never disables, moves or edits a mod",
                "本工具只读文件 —— 不会禁用、移动或修改任何模组");
        put("cli.usage.title", "Crash and error diagnostician for Minecraft", "Minecraft 报错诊断工具");
        put("cli.launcher.head", "{0} {1} - one click run", "{0} {1} —— 点开就跑");
        put("cli.launcher.done", "Finished. Press any key to close this window.",
                "跑完了。按任意键关掉这个窗口。");
        put("menu.clickable", "Click a coloured name to run it in a new window.",
                "带颜色的名称可以直接点，会在新窗口里跑。");
        put("cli.version", "One BUG Among Us (OBA) {0}", "One BUG Among Us (OBA) {0}");
        put("cli.badOption", "Unknown option {0}", "未知选项 {0}");
        put("cli.optionNeedsValue", "{0} needs a value", "{0} 需要一个值");
        put("cli.usage.body", """
                Usage:
                  oba                                   interactive menu with mouse-free keys
                  oba menu [--pick <n|name>]            interactive menu, or run one entry directly
                  oba analyze [log or crash report...]  name the failing mod and the line
                  oba mods                              list the mods folder and check for problems
                  oba mcreator                          run only the MCreator detection
                  oba watch [latest.log]                follow the log and report as it happens
                  oba threads [dump.txt]                analyse a thread dump
                  oba dump [--level threads|game|full]  write a memory dump for WinDbg
                  oba lag                          recent stall attribution (sampler runs in game)
                  oba help                              show this help

                Options:
                  --mods-dir <path>          mods folder (auto-detected by default)
                  --game-dir <path>          game root containing mods/ logs/ crash-reports/
                  --format text|md|json      output format (default text)
                  --output <file|dir>        also write the report to a file
                  --lang <en|zh>             report language (default: the system locale)
                  --pick <n|name>            for menu only: run one entry without the menu
                  --color                    force colours (also inside a pipe)
                  --no-color                 disable colours (wins over everything)
                  --no-mcreator              skip the MCreator check (faster)
                  --thread <name>            stalled thread to focus on, e.g. "Server thread"
                  --level <档位>              for dump only: threads / game / full
                  --dump-format <格式>        for dump only: minidump / heap / both
                  -q / --quiet               terse output
                  -v / --verbose             print stack traces on errors

                Exit codes: 0 clean / 2 problems found / 64 bad arguments / 70 internal error

                Examples:
                  oba analyze
                  oba analyze crash-reports/crash-2026-01-01_10.00.00-client.txt
                  oba analyze --game-dir "D:\\\\MC\\\\.minecraft" --format json --output report.json
                  oba mods --mods-dir "D:\\\\MC\\\\.minecraft\\\\mods"
                  oba watch --lang en "D:\\\\MC\\\\.minecraft\\\\logs\\\\latest.log"
                  jstack 12345 > dump.txt && oba threads dump.txt --thread "Server thread"

                The reported "failure location" looks like
                  com.example.mod.SomeClass.method (SomeClass.java:87)
                which maps straight onto the class, method and line in the author's source.
                """,
                """
                用法:
                  oba                               交互式主菜单（方向键选择）
                  oba menu [--pick <序号|名字>]     交互式主菜单，或直接运行菜单里的某一项
                  oba analyze [日志或崩溃报告...]   分析日志/崩溃报告，锁定出错的模组与位置
                  oba mods                          列出 mods 目录内容并检查常见问题
                  oba mcreator                      只做 MCreator 生成模组的识别
                  oba watch [latest.log]            实时监听日志，边跑边报错
                  oba threads [dump.txt]            分析线程转储（卡死排查）
                  oba dump [--level threads|game|full]  写一份内存转储（给 WinDbg 用）
                  oba help                          显示本帮助

                选项:
                  --mods-dir <路径>         指定 mods 目录（默认自动探测）
                  --game-dir <路径>         指定游戏根目录（含 mods/ logs/ crash-reports/）
                  --format text|md|json     输出格式（默认 text）
                  --output <文件|目录>      同时把报告写入文件
                  --lang <en|zh>            报告语言（默认跟随系统区域）
                  --pick <序号|名字>        只对 menu 有效，不进菜单直接跑某一项
                  --color                   强制彩色（管道里也给颜色）
                  --no-color                关闭颜色（优先级最高）
                  --no-mcreator             跳过 MCreator 检查（更快）
                  --thread <名称>           指定卡死线程名，如 "Server thread"
                  --level <档位>             只对 dump 有效：threads / game / full
                  --dump-format <格式>       只对 dump 有效：minidump / heap / both
                  -q / --quiet              精简输出
                  -v / --verbose            出错时打印堆栈

                退出码: 0 正常 / 2 发现问题 / 64 参数错误 / 70 内部错误

                示例:
                  oba analyze
                  oba analyze crash-reports/crash-2026-01-01_10.00.00-client.txt
                  oba analyze --game-dir "D:\\\\MC\\\\.minecraft" --format json --output report.json
                  oba mods --mods-dir "D:\\\\MC\\\\.minecraft\\\\mods"
                  oba watch --lang en "D:\\\\MC\\\\.minecraft\\\\logs\\\\latest.log"
                  jstack 12345 > dump.txt && oba threads dump.txt --thread "Server thread"

                输出中的「出错位置」形如
                  com.example.mod.SomeClass.method (SomeClass.java:87)
                直接对应模组作者源码里的类、方法和行号。
                """);
        put("cli.inventory.header", "OBA mod inventory - {0} files, {1} classes",
                "OBA 模组清单 — {0} 个文件，{1} 个类");
        put("cli.col.file", "file", "文件");
        put("cli.col.modId", "modId", "modId");
        put("cli.col.version", "version", "版本");
        put("cli.col.classes", "classes", "类数");
        put("cli.col.notes", "notes", "备注");
        put("cli.note.mcreator", "MCreator", "MCreator生成");
        put("cli.note.fabric", "Fabric mod", "Fabric模组");
        put("cli.note.fabricBridged", "Fabric mod (Connector)", "Fabric模组（Connector）");
        put("cli.note.nested", "{0} nested jars", "内嵌{0}个jar");
        put("cli.note.readError", "read error", "读取异常");
        put("cli.issuesFound", "Found {0} problem(s):", "发现 {0} 个问题:");
        put("cli.disabled.found", "{0} file(s) in the mods folder have been renamed away:",
                "mods 目录下还有 {0} 个已被重命名禁用的文件:");
        put("cli.mcreator.checking", "Checking {0} mod files for MCreator signals...",
                "正在检查 {0} 个模组文件是否有 MCreator 特征…");
        put("cli.mcreator.found", "Detected {0} MCreator generated mod(s) out of {1} scanned:",
                "检测到 {0} 个 MCreator 生成的模组（共扫描 {1} 个）:");
        put("cli.mcreator.none", "No MCreator generated mods detected.", "没有检测到 MCreator 生成的模组。");
        put("cli.confidenceScore", "confidence {0} ({1} points)", "可信度: {0}（{1} 分）");
        put("cli.watch.started", "OBA is following {0}", "OBA 实时监听: {0}");
        put("cli.watch.indexed", "{0} mods / {1} classes indexed. Press Ctrl+C to stop.",
                "已索引 {0} 个模组 / {1} 个类。按 Ctrl+C 结束。");
        put("cli.watch.readonly", "Read only: no file is modified, disabled or deleted.",
                "只读模式：不会修改、禁用或删除任何文件。");
        put("cli.watch.issue", "Problem detected [{0}] {1}", "检测到问题 [{0}] {1}");
        put("cli.watch.raw", "raw log: {0}", "原始日志: {0}");
        put("cli.watch.means", "meaning: {0}", "说明: {0}");
        put("cli.watch.advice", "advice: {0}", "建议: {0}");
        put("cli.watch.attributed", "Attributed to: {0}  [{1}]  confidence {2} ({3}%)",
                "归属: {0}  [{1}]  可信度 {2} ({3}%)");
        put("cli.watch.location", "failure location: {0}", "出错位置: {0}");
        put("cli.watch.stopped", "Stopped. Matched {0} rule finding(s), {1} of them fatal.",
                "监听结束。共命中规则 {0} 次，其中致命 {1} 次。");
        put("cli.watch.hint", "Tip: `oba analyze` runs a full pass over a whole log.",
                "提示: 用 `oba analyze` 可以对整份日志做一次完整分析。");
        put("cli.threads.collecting", "Collecting a thread dump of this process...", "正在采集当前进程的线程转储…");
        put("cli.threads.dump", "thread dump", "线程转储");
        put("cli.threads.failed", "Could not capture a thread dump", "无法获取线程转储");
        put("cli.threads.saved", "Saved to {0}", "已保存到 {0}");
        put("cli.threads.deadlock", "Deadlocked threads: {0}", "检测到死锁线程: {0}");
        put("cli.threads.otherProcess", "To analyse another process, run `jstack <pid> > dump.txt` and then",
                "若要分析别的进程，请用 jstack <pid> > dump.txt 然后运行");
        put("cli.threads.otherProcess2", "oba threads dump.txt --mods-dir <path>",
                "oba threads dump.txt --mods-dir <path>");
        put("cli.threads.none", "No thread is running mod code.", "没有任何线程正在执行模组代码。");
        put("cli.threads.suspect", "Most suspicious: {0} [{1}] confidence {2}",
                "最可疑: {0} [{1}] 可信度 {2}");

        // 游戏内命令的反馈
        put("cmd.help.title", "One BUG Among Us (OBA) {0} - read only diagnosis (nothing is modified)",
                "One BUG Among Us (OBA) {0} —— 只读报错诊断（不会修改任何文件）");
        put("cmd.help.report", "show the most recent full diagnosis", "显示最近一次捕获到的完整诊断报告");
        put("cmd.help.status", "process and index status", "进程与索引状态");
        put("cmd.help.mcreator", "list mods that look MCreator generated", "列出被识别为 MCreator 生成的模组");
        put("cmd.help.mods", "list loaded mods and duplicate ids", "列出已加载模组与重复 modId");
        put("cmd.help.threads", "capture and attribute a thread dump", "采集线程转储并分析卡死位置");
        put("cmd.help.crash", "analyse the newest crash report on disk", "分析 crash-reports 里最新的崩溃报告");
        put("cmd.help.analyze", "analyse a specific log or crash report", "分析指定日志或崩溃报告");
        put("cmd.help.reindex", "rescan mods and rebuild the class index", "重新扫描模组并重建类索引");
        put("cmd.report.none", "Nothing captured yet. Reproduce the crash, or use /oba crash.",
                "还没有捕获到错误。可以先复现一次崩溃，或用 /oba crash 分析磁盘上的崩溃报告。");
        put("cmd.report.summary", "Culprit: {0} [{1}] @ {2}  confidence {3}",
                "元凶: {0} [{1}] @ {2}  可信度 {3}");
        put("cmd.status.title", "OBA status", "OBA 状态");
        // 这两条是「标签」，右值由 GameUi 单独拼在右边，所以不能带 {0}
        put("cmd.status.last", "last located:", "最近定位:");
        put("cmd.status.gameDir", "game directory:", "游戏目录:");
        put("cmd.mcreator.none", "No MCreator signals in {0} mods.", "在 {0} 个模组中没有检测到 MCreator 生成的特征。");
        put("cmd.mods.loaded", "{0} mod file(s) loaded:", "已加载 {0} 个模组文件:");
        put("cmd.mods.duplicate", "[duplicate] {0}", "[重复] {0}");
        put("cmd.threads.collecting", "Collecting a thread dump...", "正在采集线程转储…");
        put("cmd.crash.none", "No crash report found in crash-reports.", "在 crash-reports 目录里没有找到崩溃报告。");
        put("cmd.analyze.missing", "File does not exist: {0}", "文件不存在: {0}");
        put("cmd.analyze.none", "Nothing attributable to a mod.", "没有可归属到模组的错误。");
        put("cmd.analyze.failed", "Read failed: {0}", "读取失败: {0}");
        put("cmd.reindex.start", "Rescanning mods...", "正在重新扫描模组…");
        put("cmd.reindex.done", "Index ready: {0} mods / {1} classes", "索引完成: {0} 个模组 / {1} 个类");
        put("cmd.index.empty", "The mod index is empty; run /oba reindex first.",
                "模组索引为空，先执行 /oba reindex。");
        put("cmd.badPath", "Indexing failed: {0}", "建立索引时出错: {0}");

        // 进程状态字段
        put("status.maxHeap", "max heap", "最大堆内存");
        put("status.usedHeap", "used heap", "已用堆内存");
        put("status.processors", "available processors", "可用处理器");
        put("status.threads", "live threads", "活动线程数");
        put("status.daemons", "daemon threads", "守护线程数");
        put("status.workingDir", "working directory", "工作目录");
        put("status.indexedMods", "mods indexed", "已索引模组");
        put("status.indexedClasses", "classes indexed", "已索引类");
        put("status.logWindow", "log window", "日志窗口");
        put("status.captured", "captured error lines", "捕获错误行");
        put("status.deadlocks", "deadlocked threads", "死锁线程");
        put("status.reportDir", "report folder", "报告目录");
        put("status.none", "none", "无");
        put("status.lines", "{0} of {1} lines", "{0} / {1} 行");
        put("status.errorLines", "{0} lines ({1} fatal)", "{0} 行（其中致命 {1} 行）");

        // 从日志表头解析出来的环境信息
        put("env.minecraft", "Minecraft / NeoForge", "Minecraft / NeoForge");
        put("env.neoforge", "NeoForge", "NeoForge");
        put("env.java", "Java", "Java");
        put("env.os", "OS", "操作系统");
        put("env.memory", "max memory", "最大内存");
        put("env.cpu", "CPU", "CPU");

        // 读模组文件时的错误
        put("jar.unreadable", "cannot read {0}: {1}", "无法读取 {0}: {1}");
        put("jar.walkFailed", "could not walk directory {0}: {1}", "遍历目录失败 {0}: {1}");
        put("jar.nestedFailed", "could not read nested jar {0}: {1}", "读取内嵌 jar 失败 {0}: {1}");
        put("jar.openFailed", "could not open jar {0}: {1}", "无法打开 jar {0}: {1}");
        put("jar.nestedParseFailed", "could not parse the nested jar descriptor {0}: {1}",
                "解析内嵌 jar 描述文件失败 {0}: {1}");
        put("jar.readFailed", "could not read {0}: {1}", "读取 {0} 失败: {1}");
        put("jar.parseFailed", "{0} could not be parsed: {1}", "{0} 解析失败: {1}");
        put("jar.noModsSection", "no [[mods]] section in {0}", "{0} 中没有 [[mods]] 段");
        put("jar.missingModId", "a [[mods]] entry in {0} has no modId", "{0} 中某个 [[mods]] 缺少 modId");
        put("jar.fabricNoId", "fabric.mod.json in {0} has no id", "{0} 里的 fabric.mod.json 没有 id");

        // Mod 往日志里的输出
        put("mod.enabled", "enabled: {0} (read only; no mod file is ever modified)",
                "已启用：{0}（只读诊断，不会修改任何模组文件）");
        put("mod.helpHint", "type /oba help for the available commands",
                "输入 /oba help 查看可用命令");
        put("mod.indexing", "Indexing mods...", "正在建立模组索引…");
        put("mod.indexDone", "Index ready: {0} mod files / {1} classes / {2} packages ({3} ms)",
                "索引完成：{0} 个模组文件 / {1} 个类 / {2} 个包（耗时 {3} ms）");
        put("mod.indexFailed", "Could not read the FML mod list, falling back to scanning the mods folder: {0}",
                "读取 FML 模组列表失败，改用 mods 目录扫描: {0}");
        put("rules.installed", "rule tables written to {0}: {1} file(s) {2}",
                "规则表已铺到 {0}：{1} 份 {2}");
        put("mod.locate", "Culprit: {0}  [{1}]", "定位到出错模组: {0}  [{1}]");
        put("mod.location", "Failure location: {0}", "出错位置: {0}");
        put("mod.confidence", "Confidence: {0} ({1}%)", "可信度: {0} ({1}%)");
        put("mod.exception", "Exception: {0}", "异常: {0}");
        put("mod.reportHint", "Run /oba report for the full report (read only, nothing is changed)",
                "输入 /oba report 查看完整报告（只读，不会改动任何文件）");
        put("mod.capturedNoOwner", "Captured an error, but no frame belonged to a mod. Most relevant finding: {0} - {1}",
                "捕获到错误，但没有栈帧能归属到某个模组。最相关的问题: {0} — {1}");
        put("mod.sameVerdict",
                "The same conclusion came up {0} more time(s) and was not repeated",
                "同一条结论又出现了 {0} 次，不再重复刷屏");
        put("mod.analysisFailed", "Analysis failed: {0}", "分析失败: {0}");
        put("mod.tailingStarted", "Now following the log file: {0}", "已开始监听日志文件: {0}");
        put("mod.tailingFailed", "Could not follow the log file: {0}", "监听日志文件失败: {0}");
        put("mod.readFailed", "Could not read the crash report: {0}", "读取崩溃报告失败: {0}");
        put("mod.appenderFailed", "Could not attach the log collector ({0}); falling back to file watching",
                "无法挂载日志采集器（{0}），将退回文件监听模式");
        put("mod.appenderNotStarted", "The log collector did not start; falling back to file watching",
                "日志采集器未能启动，实时监听将退回文件模式");
        put("mod.previousCrash", "The last crash report blames {0} [{1}] at {2}",
                "上次崩溃报告显示元凶是 {0} [{1}]，位置 {2}");
        put("mod.noErrors", "No error was captured this session.", "本次会话未捕获到错误。");
        put("mod.sessionSummary", "Captured {0} error lines this session ({1} fatal).",
                "本次会话共捕获 {0} 行错误（致命 {1} 行）。");
        put("companion.view", "Handed a Markdown view to the companion window: {0}",
            "已经用附属进程窗口显示：{0}");
    put("companion.viewFailed", "Could not open the companion window: {0}",
            "没能拉起附属进程窗口：{0}");
    put("cmd.window.report", "Diagnostic report", "诊断报告");
    put("cmd.window.threads", "Thread dump analysis", "线程转储分析");
    put("cmd.window.opened", "Too long for chat - opened in the companion window.",
            "内容太长，已经在附属进程窗口里打开。");
    put("companion.started", "Companion started in a second JVM (pid {0}) from {1}",
                "附属进程已在第二个 JVM 里启动（PID {0}），界面取自 {1}");
        put("companion.failed", "Could not start the companion process: {0}",
                "附属进程没启动起来：{0}");
        put("companion.missing", "Could not find our own jar under {0}; the companion stays off",
                "在 {0} 下找不到 OBA 自己的 jar，附属进程跳过");
        put("mod.memoryWarn", "Memory warning: {0} MB used of {1} MB ({2}%)",
                "内存告警: 已用 {0} MB / 上限 {1} MB ({2}%)");
        put("mod.lagWarn", "Lag detected: {0} s since the last tick", "检测到卡顿: 距上次 tick 已 {0} 秒");
        put("mod.stall", "The server thread has been stuck for {0} s (episode {1})",
                "服务器线程卡住 {0} 秒（第 {1} 次）");
        put("mod.stall.deadlock", "Thread deadlock detected", "检测到线程死锁");
        put("mod.stall.executing", "At that moment it was running: {0}  [{1}]",
                "卡住时正在执行: {0}  [{1}]");
        put("mod.stall.location", "Location: {0}", "位置: {0}");
        put("mod.stall.threadsHint", "Run /oba threads for the full thread attribution",
                "输入 /oba threads 查看完整线程归属分析");
        put("mod.stall.notModCode", ", and no thread was running mod code (vanilla or GC, most likely)",
                "，且没有线程执行模组代码（可能是原版或 GC 问题）");
        put("mod.stall.failed", "Stall analysis failed: {0}", "卡死分析失败: {0}");
        put("mod.thread.none", "No thread is running mod code.", "没有任何线程正在执行模组代码。");
        put("mod.thread.suspect", "Most suspicious: {0} [{1}] confidence {2}",
                "最可疑: {0} [{1}] 可信度 {2}");

        // 交互式菜单
        put("menu.section", "Choose an action", "选择操作");
        put("menu.label.workspace", "Workspace", "工作目录");
        put("menu.label.status", "Status", "状态");
        put("menu.label.version", "Build", "构建");
        put("menu.item.analyze", "Diagnose the newest crash or log", "诊断最新的崩溃或日志");
        put("menu.item.mods", "List loaded mods", "列出已加载模组");
        put("menu.item.mcreator", "Find MCreator generated mods", "识别 MCreator 生成的模组");
        put("menu.item.watch", "Follow latest.log live", "实时跟踪 latest.log");
        put("menu.item.threads", "Capture and attribute a thread dump", "采集并归属线程转储");
        put("menu.item.status", "Show process and index status", "查看进程与索引状态");
        put("menu.item.lang", "Switch language", "切换语言");
        put("menu.item.report", "Open the newest report file", "打开最新的报告文件");
        put("menu.item.exit", "Quit", "退出");
        put("menu.hint.run", "run", "执行");
        put("menu.hint.watch", "follow", "跟踪");
        put("menu.hint.threads", "capture", "采集");
        put("menu.hint.report", "open", "打开");
        put("menu.hint.lang", "switch", "切换");
        put("menu.hint.exit", "quit", "退出");
        put("menu.footer", "↑ ↓ select    ENTER confirm    {0} quit", "↑ ↓ 切换    ENTER 确认    {0} 退出");
        put("menu.key.exit", "Q", "Q");
        put("menu.state.ready", "Ready", "就绪");
        put("menu.state.working", "Working", "执行中");
        put("menu.state.done", "Done", "完成");
        put("menu.prompt", "Press any key to return to the menu", "按任意键回到菜单");
        put("menu.exited", "Left the menu.", "已退出菜单。");
        put("menu.noTerminal", "No interactive terminal here, printing usage instead.",
                "当前不是交互式终端，改为打印用法。");
        put("menu.lang.switched", "Language switched to {0}.", "语言已切换为 {0}。");
        put("menu.lang.current", "Current language: {0} (press 1 for Chinese, 2 for English)",
                "当前语言: {0}（按 1 切中文，按 2 切英文）");
        put("menu.report.none", "No report file yet. Run a diagnosis first.",
                "还没有报告文件，先跑一次诊断。");
        put("menu.report.opened", "Newest report: {0}", "最新报告: {0}");
        put("menu.analyze.ask", "File to diagnose (ENTER = newest crash or latest.log):",
                "要诊断的文件（回车 = 最新的崩溃报告或 latest.log）:");

        // 游戏内聊天栏。菜单项做成可以点的，所以这些文案要短
        put("gameui.click", "Click to run {0}", "点击执行 {0}");
        put("gameui.insert", "Click to put {0} in the chat box", "点击把 {0} 填进聊天框");
        put("gameui.keys.move", "move", "切换");
        put("gameui.keys.pick", "run", "执行");
        put("gameui.keys.quit", "quit", "退出");
        put("gameui.tip.clickable", "Anything with a coloured marker can be clicked.",
                "带颜色标记的都能点。");
        put("gameui.action.help", "Show this menu", "显示这个菜单");
        put("gameui.action.report", "Show the newest full report", "显示最新一份完整报告");
        put("gameui.action.status", "Process and index status", "进程与索引状态");
        put("gameui.action.mcreator", "Find MCreator generated mods", "识别 MCreator 生成的模组");
        put("gameui.action.mods", "List loaded mods", "列出已加载模组");
        put("gameui.action.threads", "Capture and attribute a thread dump", "采集并归属线程转储");
        put("gameui.action.crash", "Diagnose the newest crash report", "诊断最新的崩溃报告");
        put("gameui.action.reindex", "Rebuild the mod index", "重建模组索引");
        put("gameui.advice", "Disable {0} yourself, then start the game again. OBA never touches your files.",
                "请自行停用 {0} 后重新启动游戏，OBA 不会动你的任何文件。");
        put("gameui.step", "  {0}  {1}", "  {0}  {1}");
        put("gameui.report.more", "{0} more lines are in the report file.",
                "还有 {0} 行在报告文件里。");
        put("gameui.status.records", "Records", "记录");
        put("gameui.status.records.value", "{0} captured / {1} shown", "{0} 条已捕获 / {1} 条已展示");

        // 内存转储。文案里刻意把"只读""不外传"写清楚：
        // 看到"转储"两个字容易以为它要对内存动手
        put("dump.ready", "Memory dump ready: {0}  level={1}  format={2}",
                "内存转储已就绪：{0}  档位={1}  格式={2}");
        put("dump.start", "Writing a memory dump (level {0}, reason {1})...",
                "正在写内存转储（档位 {0}，原因 {1}）…");
        put("dump.warn.large",
                "This dump may exceed the {0} MB per-file budget ({1} MB estimated). It stays in OBADump/ on this machine.",
                "这次转储可能超过单份 {0} MB 的上限（估计约 {1} MB）——文件只写在本地 OBADump/ 目录。");
        put("dump.warn.written",
                "Dump finished: {0} MB, over the {1} MB budget. Kept in {2}, never uploaded.",
                "转储已生成：{0} MB，超过单份 {1} MB 的上限。文件留在 {2}，不会上传。");
        put("dump.done", "Dump written: {0}  ({1} MB)", "转储已写出：{0}（{1} MB）");
        put("dump.failed", "Dump failed: {0}", "转储失败：{0}");
        put("dump.skippedDisabled", "Dump is turned off in OBADump/dumpconfig (enabled=false).",
                "OBADump/dumpconfig 里把转储关了（enabled=false）。");
        put("dump.skippedRequest", "dumpconfig allows only automatic dumps (on_request=false).",
                "dumpconfig 只允许自动触发（on_request=false），这次手动请求被跳过。");
        put("dump.skippedBusy", "Another dump is still being written; try again later.",
                "上一份转储还没写完，过一会儿再试。");
        put("dump.installFailed", "Memory dump is unavailable: {0}",
                "内存转储不可用：{0}");
        put("dump.disabledByProperty", "Memory dump disabled by -Doba.dump.",
                "内存转储被 -Doba.dump 关掉了。");
        put("dump.state.notInstalled", "not available", "不可用");
        put("dump.state.dir", "dir {0}", "目录 {0}");
        put("dump.state.on", "level {0}, format {1}, keep {2}", "档位 {0}，格式 {1}，保留 {2}");
        put("dump.state.off", "switched off in dumpconfig", "dumpconfig 里关掉了");
        put("cli.lag.noGame", "This process has no Minecraft thread - the sampler only runs inside the game.",
                "这个进程里没有 Minecraft 线程——采样器只在游戏进程内跑。");
        put("cmd.lag.title", "Lag attribution", "卡顿归因");
        put("cmd.lag.state", "Sampler", "采样");
        put("cmd.lag.streak", "Last stall", "最近一次卡顿");
        put("cmd.lag.alloc", "Allocating hard", "分配很凶");
        put("cmd.lag.totals", "Where the samples went", "采样花在哪");
        put("cmd.lag.quiet", "Nothing has been slow enough to name yet.", "还没有慢到值得点名的片段。");
        put("cmd.lag.mode", "Attribution", "归属");
        put("cmd.lag.paths", "Call path", "调用链");
        put("cmd.lag.reset", "Lag statistics cleared.", "卡顿统计已清空。");
        put("cmd.lag.jfr", "JFR recording", "JFR 记录");
        put("cmd.lag.jfrSaved", "Saved", "已保存");
        put("cmd.lag.jfrOff", "JFR is off. Start the game with -Doba.lag.jfr=on to keep a rolling recording.", "JFR 记录没有开。想留一份滚动的记录，用 -Doba.lag.jfr=on 启动游戏。");
        put("cmd.lag.flame", "Lag flame graph", "卡顿火焰图");
        put("cmd.lag.flameTitle", "Lag attribution", "卡顿归因");
        put("cmd.lag.flameTick", "Tick", "tick");
        put("cmd.lag.flameFile", "Markdown", "Markdown");
        put("cmd.lag.flameJson", "JSON", "JSON");
        put("cmd.lag.alloc", "分配归因 / Allocation attribution",
                "分配归因 / Allocation attribution");
        put("cmd.lag.allocEmpty", "还没有观察到分配尖峰。/ No allocation spike seen yet.",
                "还没有观察到分配尖峰。");
        put("cmd.lag.allocMore", "还有 {0} 个模组没列出来。/ {0} more mods not listed.",
                "还有 {0} 个模组没列出来。");
        put("cmd.lag.flameFailed", "could not open the window; the files above are still there",
                "窗口没能打开，不过上面两个文件已经写好了");
        put("cmd.status.dump", "Memory dump", "内存转储");
        put("cmd.dump.title", "Memory dump", "内存转储");
        put("cmd.dump.started", "Started writing a dump in the background.",
                "已在后台开始写转储。");
        put("cmd.dump.folder", "Folder", "目录");
        put("cmd.dump.notInstalled", "not available (see the log)", "不可用（看日志里的原因）");
        put("cmd.dump.hint", "The file stays on this machine. Review it before sharing: "
                        + "a full dump can contain chat text, server addresses and tokens.",
                "文件只留在这台机器上。分享前请自己过一遍：完整档可能含聊天内容、"
                        + "服务器地址与登录令牌。");
        put("cli.dump.done", "Dump written. The note file is at {0}",
                "转储已写出。说明文件在 {0}");
        put("cli.dump.failed", "Dump failed. Nothing was written to {0}",
                "转储失败，{0} 里没有新文件");

        // 聊天栏里几个标题和正文分段
        put("cmd.help.title.short", "One BUG Among Us", "One BUG Among Us");
        put("cmd.help.more", "Commands that need an argument", "需要带参数的命令");
        put("gameui.action.info", "a mod's description and metadata", "模组简介与元数据");
        put("gameui.action.analyze", "diagnose one file", "诊断指定的某个文件");
        put("cmd.mcreator.title", "MCreator generated mods", "MCreator 生成的模组");
        put("cmd.mods.title", "Loaded mods", "已加载的模组");
        put("cmd.info.id", "mod id: {0}", "modId: {0}");
        put("cmd.info.meta", "Metadata", "元数据");
        put("cmd.info.path", "Path", "路径");
        put("cmd.report.dir", "Report dir", "报告目录");

        // ---- 访问转换器（AT） ----
        put("rule.at_final.title", "Two mods' access transformers disagree on the same field",
                "两个模组的访问转换器把同一个字段改成了相反的状态");
        put("rule.at_final.advice", "An access transformer wrote public+f (force final) or public-f on a field another mod also touches; NeoForge merges them all and aborts. "
                        + "The message names the class and field but often not the jar: search every jar's META-INF/accesstransformer.cfg for that field, "
                        + "or run /oba probe, which lists the mods using +f. The mod author should write public instead of public+f.",
                "有模组的访问转换器对某个字段写了 public+f（强制 final）或 public-f，另一个模组也动了同一个字段，NeoForge 合并时直接中止。"
                        + "报错里通常只有类和字段、没有 jar 名：到每个 jar 的 META-INF/accesstransformer.cfg 里搜这个字段，"
                        + "或者跑 /oba probe，它会把用了 +f 的模组列出来。模组作者应该写 public 而不是 public+f。");
        put("rule.at_missing.title", "A mod declares an access transformer file that is not in its jar",
                "有个模组声明了访问转换器文件，但 jar 里没有");
        put("rule.at_missing.advice", "The message names the mod. The jar is either built wrong or repacked by a launcher; "
                        + "reinstall that mod from its official download, or ask the author to drop the manifest entry (or ship the .cfg).",
                "报错里已经点名了模组。这个 jar 要么打包时漏了文件，要么被启动器解包重压过；"
                        + "从官方来源重新装这个模组，或者请作者补上 .cfg / 去掉清单里的声明。");
        put("rule.at_merge.title", "Access transformer merging failed during startup",
                "启动时合并访问转换器失败了");
        put("rule.at_merge.advice", "This happens before the main menu and often before a crash report is written. "
                        + "Look at debug.log (not latest.log) for the line just before the exception: it names the last AT merged. "
                        + "Run /oba probe to list mods using forced final.",
                "这发生在主菜单之前，常常连崩溃报告都来不及写。去 debug.log（不是 latest.log）里看异常前最后一行，"
                        + "那里写着最后合入的那个 AT。跑 /oba probe 可以列出用了强制 final 的模组。");

        // ---- 主动诊断（HealthProbe） ----
        put("probe.heap.small.title", "The heap is too small for a modded client",
                "给模组客户端留的堆太小了");
        put("probe.heap.small.detail", "The JVM may use at most {0} MB, {1} MB already in use.",
                "JVM 最多只能用 {0} MB，现在已用 {1} MB。");
        put("probe.heap.small.advice", "Raise -Xmx to at least 2048M (4096M for large packs) or the game will hit OutOfMemoryError sooner or later.",
                "把 -Xmx 提到至少 2048M（大型整合包给 4096M），否则迟早 OutOfMemoryError。");
        put("probe.heap.tight.title", "The heap leaves little room for a large pack",
                "堆留给大型整合包的余量不多");
        put("probe.heap.tight.detail", "The JVM may use at most {0} MB.", "JVM 最多只能用 {0} MB。");
        put("probe.heap.tight.advice", "2048M is fine for a light pack; 400+ mods usually want 4096M-6144M.",
                "轻量整合包 2048M 够用；400 个模组以上一般要 4096M~6144M。");
        put("probe.heap.pressure.title", "The heap is nearly full right now", "这会儿堆快满了");
        put("probe.heap.pressure.detail", "{0}% of the heap is in use ({1} MB of {2} MB).",
                "堆已经用了 {0}%（{1} MB / {2} MB）。");
        put("probe.heap.pressure.advice", "If this stays high after a GC, something is holding objects; take a memory dump and look at the biggest classes.",
                "如果 GC 之后还是这么高，说明有东西攥着对象不放；写一份内存转储看哪类对象最多。");
        put("probe.gc.serial.title", "The JVM is using a single-threaded collector",
                "JVM 用的是单线程垃圾回收器");
        put("probe.gc.serial.detail", "Collectors: {0}", "回收器：{0}");
        put("probe.gc.serial.advice", "For a modded client use G1 (Java 17+ default) or ZGC on Java 21+, not SerialGC/MarkSweepCompact.",
                "模组客户端用 G1（Java 17+ 默认）或 Java 21+ 的 ZGC，不要 SerialGC/MarkSweepCompact。");
        put("probe.gc.slow.title", "Garbage collection is eating a lot of time",
                "垃圾回收占掉了不少时间");
        put("probe.gc.slow.detail", "Average pause {0} ms across {1} collections, {2} s in total.",
                "{1} 次回收平均停 {0} ms，累计 {2} 秒。");
        put("probe.gc.slow.advice", "A few hundred MB of garbage per second is normal for big packs; pauses over 200 ms usually mean the heap is too small or something allocates too much. Check /oba lag for who.",
                "大型整合包每秒产生几百 MB 垃圾是正常的；平均停 200 ms 以上通常是堆太小或有东西疯狂分配。用 /oba lag 看是谁。");
        put("probe.metaspace.title", "Metaspace is close to its limit", "元空间快到上限了");
        put("probe.metaspace.detail", "{0} MB of {1} MB used.", "已用 {0} MB / {1} MB。");
        put("probe.metaspace.advice", "Raise -XX:MaxMetaspaceSize or drop mods that generate classes at runtime.",
                "提高 -XX:MaxMetaspaceSize，或者去掉那些运行时疯狂生成类的模组。");
        put("probe.deadlock.title", "Threads are deadlocked", "有线程互相等死了");
        put("probe.deadlock.detail", "{0} thread(s) are in a deadlock cycle.", "{0} 个线程卷进了死锁环。");
        put("probe.deadlock.advice", "The game cannot recover from this. Take a thread dump (/oba threads) and report it to the mods listed below.",
                "这种状态游戏自己恢复不了。用 /oba threads 留一份线程转储，把下面点到的模组报给作者。");
        put("probe.blocked.title", "Many threads are waiting on locks", "很多线程卡在锁上");
        put("probe.blocked.detail", "{0} of {1} threads are BLOCKED.", "{1} 个线程里有 {0} 个处于 BLOCKED。");
        put("probe.blocked.advice", "A few is normal while chunks load. If it stays high while standing still, /oba lag shows which mod holds the lock.",
                "加载区块时几个是正常的。站着不动还一直这么多的话，/oba lag 能看出是谁攥着锁。");
        put("probe.at.title", "Access transformers force-final fields ({0} mod(s))",
                "访问转换器里有强制 final 的写法（{0} 个模组）");
        put("probe.at.detail", "{0} line(s) across {1} mod(s) use +f/-f. NeoForge merges all ATs; two mods forcing the same field in opposite directions abort startup with 'Invalid AT final conflicts'.",
                "共 {0} 行、涉及 {1} 个模组。NeoForge 会把所有 AT 合并，两个模组对同一字段反向强制就会以 'Invalid AT final conflicts' 直接起不来。");
        put("probe.at.advice", "If the game fails at startup with that message, remove the mods listed below one by one; a mod author should write 'public' instead of 'public+f'.",
                "如果启动时就报这句话，按下面清单逐个拿掉模组；模组作者应该写 'public' 而不是 'public+f'。");
        put("probe.hs_err.title", "A previous JVM crash left {0} hs_err file(s)",
                "上次 JVM 崩溃留下了 {0} 个 hs_err 文件");
        put("probe.hs_err.detail", "These files record a native crash (SIGSEGV, out of memory in the C heap, a GPU driver fault). The game log usually says nothing about it.",
                "这些文件记的是原生层崩溃（SIGSEGV、C 堆耗尽、显卡驱动出错），游戏日志里通常什么都没有。");
        put("probe.hs_err.advice", "Read the first 20 lines: the signal and the failing frame usually name the library (nvoglv64 = NVIDIA, amdvlk64 = AMD).",
                "看前 20 行：信号和出错的帧一般能指出是哪个库（nvoglv64 是 NVIDIA，amdvlk64 是 AMD）。");
        put("probe.duplicate.title", "{0} mod id(s) come from more than one jar",
                "{0} 个 modId 出现在不止一个 jar 里");
        put("probe.duplicate.detail", "Two copies of the same mod load, the later one usually wins and the earlier one's mixins may still apply.",
                "同一个模组装了两份，后加载的通常生效，但前一份的 Mixin 可能还挂着。");
        put("probe.duplicate.advice", "Delete the older copy; if both are needed, they are different mods sharing an id and cannot coexist.",
                "删掉旧的那份；如果两份都需要，那就是两个模组撞了 id，没法共存。");
        put("probe.many.title", "{0} mods is a lot", "{0} 个模组算很多了");
        put("probe.many.detail", "Every mod adds classes, mixins and usually a config screen.",
                "每个模组都会加类、加 Mixin，通常还加配置界面。");
        put("probe.many.advice", "Keep -Xmx at 4G or more, and expect 60-120 s to the main menu.",
                "把 -Xmx 放在 4G 以上，进主菜单按 60~120 秒预期。");

        // ---- /oba probe 与 /oba config ----
        put("cmd.probe.title", "Health probe", "主动诊断");
        put("cmd.probe.none", "Nothing worth flagging right now.", "目前没有发现要提醒的问题。");
        put("cmd.probe.saved", "Saved to {0}", "已保存到 {0}");
        put("cmd.probe.busy", "A probe is already running.", "上一轮诊断还没跑完。");
        put("cmd.config.title", "Configuration", "配置文件");
        put("cmd.config.reloaded", "Reloaded {0}", "已重新读取 {0}");
        put("cmd.config.written", "Wrote defaults into {0}", "已把默认值写进 {0}");
        put("cmd.config.missing", "No config file yet; it will be created on first run.",
                "还没有配置文件，第一次启动时会自动写一份。");
        put("cmd.config.file", "File", "文件");
        put("cmd.config.hint", "Edit it in a text editor, then /oba config reload", "改完存盘，敲 /oba config reload 就生效");
        put("probe.folder", "Reports", "报告目录");
        put("cmd.probe.folder", "Reports", "报告目录");
        put("cmd.api.title", "Reports from other mods", "模组报上来的问题");
        put("cmd.api.empty", "No mod has reported anything yet.", "还没有模组报过东西。");
        put("cmd.api.usage", "A mod can call dev.oba.api.ObaApi.report(id)...send(); see docs/mod-api.md.", "模组可以调 dev.oba.api.ObaApi.report(id)...send()，用法见 docs/mod-api.md。");
        put("cmd.api.more", "...and {0} more, see /oba api save", "……还有 {0} 条，用 /oba api save 看全部");
        put("cmd.rules.title", "Rule pack", "规则库");
        put("cmd.rules.hint", "Drop the TSV files into config/oba/rules, then /oba rules reload", "把 TSV 放进 config/oba/rules，再 /oba rules reload");
        put("cmd.rules.reloaded", "Rule pack reloaded", "规则库已重新读取");
        put("probe.at.single", "one mod", "一个模组");
    }
}
