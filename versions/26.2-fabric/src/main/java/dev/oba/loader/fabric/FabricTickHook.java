// Fabric 的服务端 tick 挂载点。
//
// Forge 那一套靠事件类名 + Phase 判断一 tick 跑两遍的问题，在 Fabric 上没有：
// fabric-api 的 ServerTickEvents.END_SERVER_TICK 就是每 tick 结束时回调一次。
// 代价是 Fabric 轨道必须把 fabric-api 当必需前置 —— 没有它这个回调不存在，
// 看门狗里"按 tick 间隔判断卡死"的那部分会退化成不工作。
package dev.oba.loader.fabric;

import dev.oba.loader.TickHook;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public final class FabricTickHook implements TickHook {

    private final Runnable onStart;
    private final Runnable onTick;
    private final Runnable onStopping;

    public FabricTickHook(Runnable onStart, Runnable onTick, Runnable onStopping) {
        this.onStart = onStart;
        this.onTick = onTick;
        this.onStopping = onStopping;
    }

    @Override
    public void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                onTick.run();
            } catch (Throwable ignored) {
                // 看门狗自己会记日志，别让它把服务端 tick 带崩
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            try {
                onStopping.run();
            } catch (Throwable ignored) {
                // 停服阶段的异常不该阻止存档落盘
            }
        });
    }

    @Override
    public String describe() {
        return "fabric-api ServerTickEvents.END_SERVER_TICK";
    }

    @Override
    public void onTickStart() {
        onStart.run();
    }

    @Override
    public void onTick() {
        onTick.run();
    }

    @Override
    public void onStopping() {
        onStopping.run();
    }
}
