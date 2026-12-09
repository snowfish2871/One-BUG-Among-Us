// Fabric 轨道的客户端入口。
//
// 和 ObaMod 分成两个类，因为 fabric.mod.json 把 client 入口单独声明：
// 专用服务器根本不会加载这个类，里面写的 net.minecraft.client.* 也就不会被解析。
// 这一点比 Forge/NeoForge 省事 —— 那边要自己反射探 dist 才能避免类加载。
package dev.oba.mod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

public final class ObaClient implements ClientModInitializer {

    private final ObaLifecycle lifecycle = ObaLifecycle.get();

    @Override
    public void onInitializeClient() {
        // 客户端怎么读语言、怎么量字体宽度，是这一侧的事，塞给共享生命周期去调
        ObaLifecycle.registerSafely(
                () -> lifecycle.setClientReadyAction(ClientLanguage::applyFromOptions), "clientReady");
        // 聊天栏的排版得按真字体宽度算，服务端没有字体这个概念
        ObaLifecycle.registerSafely(ClientFont::install, "clientFont");
        // 开发机上给聊天栏界面拍照用（tools/ui-shot.ps1），不设参数永远不会触发
        if (System.getProperty("oba.ui.shot") != null) {
            ObaLifecycle.registerSafely(UiShot::arm, "uiShot");
        }

        // 进游戏之后先按当前语言跑一遍，之后每次进世界再同步
        ObaLifecycle.registerSafely(
                () -> ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
                    ObaLifecycle.get().onClientReady();
                    ClientLanguage.applyFromOptions();
                }),
                "clientStarted");
        // 客户端关掉时把这次会话的报告落盘。正常退出走这里，
        // 崩溃走的是 ObaLifecycle 里那条退出钩子
        ObaLifecycle.registerSafely(
                () -> ClientLifecycleEvents.CLIENT_STOPPING.register(client -> lifecycle.onGameShuttingDown()),
                "clientStopping");
    }
}
