// 模组生命周期的共享部分。
//
// Forge 和 NeoForge 的入口点长得很像但类名全不一样：@Mod 在
// net.minecraftforge.fml.common 还是 net.neoforged.fml.common、
// 事件总线叫 MinecraftForge.EVENT_BUS 还是 NeoForge.EVENT_BUS。
// 所以入口类按轨道各写一份，真正干活的逻辑全在这里，
// 两边只是各自把事件转进来。
package dev.oba.mod;

import dev.oba.core.Diagnosis;
import dev.oba.core.Lang;
import dev.oba.core.Oba;
import dev.oba.dump.ObaDump;
import dev.oba.prof.LagProfiler;
import dev.oba.loader.Loader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class ObaLifecycle {

    private static final Logger LOGGER = LogManager.getLogger(Oba.MOD_ID);

    private static volatile ObaLifecycle instance;

    private final Diagnostics diagnostics = Diagnostics.get();
    private final LagProfiler profiler = new LagProfiler();
    private final Watchdog watchdog = new Watchdog(diagnostics);
    private final ObaCommands commands = new ObaCommands(diagnostics);
    private final dev.oba.rules.RulePack rules = new dev.oba.rules.RulePack();
    // 事件注册失败过就记下来，状态命令里能看见
    private volatile boolean initialized;
    private volatile dev.oba.probe.HealthProbe.Result lastProbe;
    private final java.util.concurrent.atomic.AtomicBoolean probeBusy = new java.util.concurrent.atomic.AtomicBoolean();

    private ObaLifecycle() {
    }

    public static ObaLifecycle get() {
        ObaLifecycle local = instance;
        if (local == null) {
            synchronized (ObaLifecycle.class) {
                local = instance;
                if (local == null) {
                    local = new ObaLifecycle();
                    instance = local;
                }
            }
        }
        return local;
    }

    public LagProfiler profiler() {
        return profiler;
    }

    /** 最近一次主动诊断的结果；还没跑过就是 null。 */
    /** 规则库（把日志翻成人话的那套表）；没装就是空壳，翻译时按原样返回。 */
    public dev.oba.rules.RulePack rules() {
        return rules;
    }

    /** 重新读一遍规则库目录。规则文件是纯文本，改完不用重启游戏。 */
    public void reloadRules() {
        try {
            java.nio.file.Path dir = rulesDirectory();
            // jar 里带着一份表：目录里缺哪个就铺哪个，已有的不动
            java.util.List<String> seeded = dev.oba.rules.RulePack.seedDefaults(dir);
            dev.oba.rules.RulePack fresh = dev.oba.rules.RulePack.load(dir);
            rules.reload(fresh);
            // 分析流程是无状态跑的，从静态入口取当前这一份
            dev.oba.rules.RulePack.active(rules);
            if (!seeded.isEmpty()) {
                LOGGER.info("{}" + Lang.get("rules.installed", dir,
                        seeded.size(), String.join(" ", seeded)), Oba.LOG_PREFIX);
            }
        } catch (Throwable t) {
            LOGGER.debug("{}rules reload failed: {}", Oba.LOG_PREFIX, t.toString());
        }
    }

    /** 规则库目录：配置里给的相对路径按游戏目录算。 */
    private java.nio.file.Path rulesDirectory() {
        String configured = dev.oba.config.ObaConfig.get().text("rules.dir", "config/oba/rules");
        java.nio.file.Path dir = java.nio.file.Paths.get(configured);
        if (!dir.isAbsolute()) {
            java.nio.file.Path game = diagnostics.resolveGameDir();
            if (game != null) {
                dir = game.resolve(configured);
            }
        }
        return dir;
    }

    public dev.oba.probe.HealthProbe.Result lastProbe() {
        return lastProbe;
    }


    public Diagnostics diagnostics() {
        return diagnostics;
    }

    /** 主动诊断单飞：同一时间只跑一份。 */
    public dev.oba.probe.HealthProbe.Result probeNow(String reason) {
        if (!probeBusy.compareAndSet(false, true)) {
            return null;
        }
        try {
            java.nio.file.Path dir = diagnostics.resolveGameDir();
            boolean scanAt = dev.oba.config.ObaConfig.get().bool("diag.probe.atFile", true);
            boolean deadlock = dev.oba.config.ObaConfig.get().bool("diag.probe.deadlock", true);
            java.util.List<dev.oba.core.ModSource> mods = diagnostics.sources();
            dev.oba.probe.HealthProbe.Result result = deadlock || scanAt
                    ? dev.oba.probe.HealthProbe.run(dir, mods, scanAt)
                    : dev.oba.probe.HealthProbe.run(dir, mods, false);
            lastProbe = result;
            java.nio.file.Path file = dev.oba.probe.HealthProbe.write(result, diagnostics.reportDirectory(),
                    dev.oba.core.Lang.isChinese());
            for (String line : dev.oba.probe.HealthProbe.render(result, dev.oba.core.Lang.isChinese())) {
                diagnostics.emit(line);
            }
            if (file != null) {
                diagnostics.emit(dev.oba.core.Lang.get("cmd.probe.saved", file.getFileName().toString()));
            }
            return result;
        } catch (Throwable t) {
            LOGGER.debug("{}health probe failed: {}", Oba.LOG_PREFIX, t.toString());
            return null;
        } finally {
            probeBusy.set(false);
        }
    }

    /** 起一条后台线程：进游戏 diag.probe.delay 秒后跑第一次，之后每 diag.probe.interval 秒复查一次。 */
    public void startProbeLoop() {
        dev.oba.config.ObaConfig cfg = dev.oba.config.ObaConfig.get();
        if (!cfg.bool("diag.probe", true)) {
            return;
        }
        long delay = Math.max(10, cfg.integer("diag.probe.delay", 120));
        long interval = Math.max(0, cfg.integer("diag.probe.interval", 600));
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(delay * 1000L);
            } catch (InterruptedException e) {
                return;
            }
            while (true) {
                probeNow("timer");
                if (interval <= 0) {
                    return;
                }
                try {
                    Thread.sleep(interval * 1000L);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "oba-probe");
        t.setDaemon(true);
        t.start();
    }


    public Watchdog watchdog() {
        return watchdog;
    }

    public ObaCommands commands() {
        return commands;
    }

    public boolean initialized() {
        return initialized;
    }

    // 构造函数里第一件事：装采集器、建索引、挂退出钩子。
    // 这一段和加载器无关，两边共用
    public void start() {
        // 自己的输出走标准 logger，这样和别人的日志落在一处，
        // 采集器也才能认出并忽略它
        diagnostics.setOutput(line -> LOGGER.info(line));

        // 统一配置先装：后面每个功能都要问它开没开。
        // 这一步失败（比如游戏目录只读）就退回全默认值，不能因为读不到配置就不工作
        try {
            dev.oba.config.ObaConfig.get().load(diagnostics.resolveGameDir());
        } catch (Throwable t) {
            LOGGER.debug("{}ObaConfig load failed: {}", Oba.LOG_PREFIX, t.toString());
        }
        if (!dev.oba.config.ObaConfig.get().bool("enabled", true)) {
            LOGGER.info("{}" + Lang.get("mod.disabledByConfig"), Oba.LOG_PREFIX);
            return;
        }
        // 模组通过 API 报上来的错误攒在这里，退出或点名时一起带走
        dev.oba.api.ExternalReports.sink(line -> LOGGER.info(line));

        // 整个初始化都包起来。这是个诊断工具，最不该做的事就是自己把游戏弄崩；
        // 而它又要在多个小版本和多套加载器上跑，万一哪个 API 变了，
        // 正确的表现是安静地不工作，而不是拦住启动
        try {
            // 采集器要在构造函数里就挂上。在构造阶段就抛异常的模组并不少见，
            // 而 FMLCommonSetupEvent 要等所有模组构造完才触发 —— 挂在那边的话，
            // 只要有模组在构造阶段就炸，这一整场运行什么都采集不到
            dev.oba.config.ObaConfig cfg = dev.oba.config.ObaConfig.get();
            if (cfg.bool("diag.log", true)) {
                DiagnosticAppender.install(diagnostics);
            }
            // 索引挪到后台建。它要把每一个模组 jar 解开读一遍类名，
            // 整合包大的时候这就是启动变慢的主因；而索引没好之前撞上的致命错误
            // 会先攒在 verdictPending 里，建完立刻补一份结论，所以不用再抢时间
            diagnostics.reindex(true, diagnostics::armImmediateAnalysis, false);
            // 记下此刻已有的崩溃报告，之后新出现的才算这次的
            diagnostics.rememberExistingCrashReports();
            // 索引还没建的时候先盯文件。diag.log 是「读日志并给结论」的总闸：
            // 以前只挡了 appender，文件监听和退出拾取照跑，关了开关的人照样拿到报告
            if (cfg.bool("diag.log", true)) {
                diagnostics.startTailing();
            }
            diagnostics.installExitHook();
            // 附属进程跟游戏是两个进程，越早拉起来越好：游戏在构造阶段就被杀掉的
            // 那种崩溃，本进程的退出钩子根本不会跑，只剩它能发现"游戏没了"。
            // 客户端才启动，服务端没有窗口可弹；找不到可执行文件时这里什么都不做
            Companion.setOutput(line -> LOGGER.info(line));
            Companion.start();
            // 内存转储。它自己会读 OBADump/dumpconfig，配置里关着就什么都不做；
            // 装不上（比如系统里没有 dbghelp）也只是少一个功能，不影响别的
            ObaDump.setOutput(line -> LOGGER.info(line));
            ObaDump.install(diagnostics);
            // 卡顿归因默认开着：它只在「一段连续忙碌超过 100 ms」时才汇总，平时几乎不花钱。
            // 采样器默认开着：每 10 毫秒一次取样，只有连续忙碌超过 100 毫秒时才会汇总成一条结论。
            // 想关掉就给 -Doba.lag=off，命令行和游戏内的 /oba lag 仍然能看历史统计。
            if (cfg.propertyThenBool("oba.lag", "lag.enabled", true)) {
                profiler.start();
            // 看门狗量到的 tick 起止交给采样器统计，两边各管一段：
            // 看门狗只负责在 tick 开始/结束时叫一声，统计全在 LagProfiler 里
            watchdog.tickMeter(profiler);
            }
            // 规则库是可选件：目录不在、表是空的都不影响别的功能
            if (cfg.bool("rules.enabled", true)) {
                reloadRules();
            }
            startProbeLoop();
            initialized = true;
        } catch (Throwable t) {
            LOGGER.warn("{}" + Lang.get("mod.initFailed", t), Oba.LOG_PREFIX);
        }
    }

    // 所有模组都构造完了。建索引、启动看门狗
    public void onCommonSetup() {
        try {
            // 客户端这时可能已经能读到玩家语言了；服务端就用 JVM 区域
            if (Loader.env().mods().isEmpty()) {
                // 加载器还没准备好列模组，等一下服务器启动事件再补
                LOGGER.debug("{}mod list not ready yet, will retry on server start", Oba.LOG_PREFIX);
            }
            // 构造函数里已经建过一份，这里只在 mods 目录变过时才重扫
            diagnostics.reindex(true, null, false);
            watchdog.start();
            LOGGER.info("{}" + Lang.get("mod.enabled", Oba.VERSION, Loader.env().loaderName()),
                    Oba.LOG_PREFIX);
            LOGGER.info("{}" + Lang.get("mod.reportFolder", diagnostics.reportDirectory()),
                    Oba.LOG_PREFIX);
            LOGGER.info("{}" + Lang.get("mod.helpHint"), Oba.LOG_PREFIX);
        } catch (Throwable t) {
            LOGGER.warn("{}" + Lang.get("mod.initFailed", t), Oba.LOG_PREFIX);
        }
    }

    // 客户端初始化完成，可以读玩家选的语言了。
    // 具体怎么读是客户端侧的事，各轨道的入口把动作塞进来 ——
    // 共享代码不该知道 Minecraft 客户端那些类
    private volatile Runnable clientReady;

    // 由各轨道的入口调用，登记"客户端就绪时做什么"
    public void setClientReadyAction(Runnable action) {
        this.clientReady = action;
    }

    public void onClientReady() {
        Runnable action = clientReady;
        if (action == null) {
            return;
        }
        try {
            action.run();
        } catch (Throwable t) {
            LOGGER.debug("{}" + Lang.get("mod.clientReadyFailed", t), Oba.LOG_PREFIX);
        }
    }

    // 服务器起来了，索引缺了或者过期就补一次
    public void onServerStarted() {
        try {
            analyzeLeftoverCrash();
        } catch (Throwable t) {
            // 这是事件总线上的回调，抛出去就是一次「服务端启动即崩」
            LOGGER.warn("{}" + Lang.get("mod.analysisFailed", t), Oba.LOG_PREFIX);
        }
    }

    private void analyzeLeftoverCrash() {
        if (diagnostics.sources().isEmpty()) {
            diagnostics.reindex(true, null);
        }
        // 把上次留下的崩溃报告顺手报一下
        diagnostics.analyzeNewestCrashReport().ifPresent(report -> {
            Diagnosis.Finding primary = report.primarySuspect();
            if (primary != null) {
                LOGGER.info("{}" + Lang.get("mod.previousCrash", primary.display(),
                                primary.fileName(), primary.firstLocatedFrame() == null
                                        ? "?" : primary.firstLocatedFrame().location()),
                        Oba.LOG_PREFIX);
            }
        });
    }

    // 服务器要停了
    public void onServerStopping() {
        printSessionSummary();
    }

    // 游戏进程要结束时兜底。崩到 FML 都收不了场的情况下，
    // 采集到的堆栈和分析结果也能留一份在 logs 目录里
    public void onGameShuttingDown() {
        diagnostics.writeReportOnExit();
        diagnostics.shutdown();
        // 采样线程与 JFR 记录一起收掉：JFR 不关会把滚动记录留在内存里，退出会多等一会儿
        profiler.stop();
    }

    private void printSessionSummary() {
        if (diagnostics.capturedFatals() == 0 && diagnostics.capturedErrors() == 0) {
            LOGGER.info("{}" + Lang.get("mod.noErrors"), Oba.LOG_PREFIX);
            return;
        }
        LOGGER.info("{}" + Lang.get("mod.sessionSummary",
                        diagnostics.capturedErrors(), diagnostics.capturedFatals()),
                Oba.LOG_PREFIX);
        for (String verdict : diagnostics.recentVerdicts()) {
            LOGGER.info("{}", verdict);
        }
    }

    // 注册一个东西，失败就记一句，不影响其他部分
    public static void registerSafely(Runnable action, String what) {
        try {
            action.run();
        } catch (Throwable t) {
            LOGGER.warn("{}" + Lang.get("mod.registerFailed", what, t), Oba.LOG_PREFIX);
        }
    }
}
