// 把玩家在游戏里选的语言告诉引擎，让报告语言跟着游戏走（Fabric 版）。
//
// 只在客户端生效：专用服务器没有语言选项，那边由 JVM 区域或 -Doba.lang 决定。
// 这个类只会被 ObaClient 调用，而 ObaClient 只有客户端加载器会实例化，
// 所以 net.minecraft.client.* 在这里出现是安全的。
package dev.oba.mod;

import dev.oba.core.Lang;
import net.minecraft.client.Minecraft;

public final class ClientLanguage {

    // 读当前语言设置并推给引擎
    public static void applyFromOptions() {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null || minecraft.getLanguageManager() == null) {
                return;
            }
            String code = minecraft.getLanguageManager().getSelected();
            if (code != null && !code.isBlank()) {
                Lang.setGameLanguage(code);
            }
        } catch (Throwable ignored) {
            // 客户端刚起来或没有界面时拿不到设置，这时用 JVM 区域兜底就行
        }
    }

    private ClientLanguage() {
    }
}
