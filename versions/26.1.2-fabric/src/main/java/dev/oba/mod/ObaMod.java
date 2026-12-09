// Fabric 轨道的模组入口（26.x 起）。
//
// Fabric 没有 @Mod 注解，也没有构造注入：入口由 fabric.mod.json 的 entrypoints
// 指定，加载器直接调 onInitialize()。所以这里的手动活比 Forge/NeoForge 少一点，
// 但"客户端专属的事只在客户端做"这条规矩要自己守 —— Fabric 会分别加载
// main 和 client 两个入口，客户端类只要不在 main 里出现就不会被专用服务器碰到。
//
// 真正干活的逻辑都在共享的 ObaLifecycle 里，这里只负责把加载器事件接进去。
package dev.oba.mod;

import dev.oba.core.Oba;
import dev.oba.loader.fabric.FabricEnv;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

public final class ObaMod implements ModInitializer {

    private final ObaLifecycle lifecycle = ObaLifecycle.get();

    @Override
    public void onInitialize() {
        // 先把加载器实现装进共享代码，后面所有取模组列表、取游戏目录的调用都走它
        ObaLifecycle.registerSafely(() -> new FabricEnv().init(), "loaderEnv");
        // 语言要在最早的时候定下来：模组如果在构造阶段就崩，
        // 后面的初始化事件不会触发，那次读语言就没机会跑了
        EarlyLanguage.seedIfClient();

        lifecycle.start();

        // tick 事件来自 fabric-api，没有它这一段会失败，但别的功能照常
        ObaLifecycle.registerSafely(
                () -> lifecycle.watchdog().tickHook(FabricEnv::tickHook).register(), "tick");

        // 服务端生命周期：开始分析上次留下的崩溃报告、停服时打会话小结、
        // 停服完成后把报告落盘
        ObaLifecycle.registerSafely(
                () -> ServerLifecycleEvents.SERVER_STARTED.register(server -> lifecycle.onServerStarted()),
                "serverStarted");
        ObaLifecycle.registerSafely(
                () -> ServerLifecycleEvents.SERVER_STOPPING.register(server -> lifecycle.onServerStopping()),
                "serverStopping");
        ObaLifecycle.registerSafely(
                () -> ServerLifecycleEvents.SERVER_STOPPED.register(server -> lifecycle.onGameShuttingDown()),
                "serverStopped");

        // /oba 命令树。Fabric 的命令注册是回调式的，拿到的 dispatcher
        // 和 Forge 那条链上一个东西，所以共享代码不用改
        ObaLifecycle.registerSafely(
                () -> CommandRegistrationCallback.EVENT.register(
                        (dispatcher, registry, environment) -> lifecycle.commands().onRegisterCommands(dispatcher)),
                "commands");
    }

    // 供 ObaClient 判断用：这一份入口只在主侧加载，客户端判断在 ObaClient 里做
    static String modId() {
        return Oba.MOD_ID;
    }
}
