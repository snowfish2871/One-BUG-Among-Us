// Fabric 轨道的加载器适配实现（26.x 起）。
//
// Fabric 和 Forge/NeoForge 不一样的地方：它没有自己的 mods.toml，模组信息在
// fabric.mod.json 里；加载器也不提供"正在运行的模组列表"这种统一入口，
// 得从 FabricLoader 的容器里一个个取。这里把这些差异收在这一个类里，
// 共享代码只看到 LoaderEnv 那五个方法。
package dev.oba.loader.fabric;

import dev.oba.loader.LoadedMod;
import dev.oba.loader.Loader;
import dev.oba.loader.LoaderEnv;
import dev.oba.loader.TickHook;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class FabricEnv implements LoaderEnv {

    @Override
    public String loaderName() {
        // 版本号一并带上：报告里写 "Fabric 0.20.1" 比只写 "Fabric" 有用
        try {
            Optional<ModContainer> self = FabricLoader.getInstance().getModContainer("fabricloader");
            if (self.isPresent()) {
                return "Fabric " + self.get().getMetadata().getVersion().getFriendlyString();
            }
        } catch (Throwable ignored) {
            // 取不到就退回到没有版本号的说法
        }
        return "Fabric";
    }

    @Override
    public List<LoadedMod> mods() {
        List<LoadedMod> out = new ArrayList<>();
        try {
            for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
                try {
                    ModMetadata meta = container.getMetadata();
                    Path file = firstPath(container);
                    out.add(new LoadedMod(meta.getId(), meta.getName(),
                            meta.getVersion().getFriendlyString(), file));
                } catch (Throwable ignored) {
                    // 元数据坏掉的条目就不进索引，没别的办法
                }
            }
        } catch (Throwable ignored) {
            // 加载器还没起来，返回空表
        }
        return out;
    }

    // 一个模组可能有多个根路径（jar 本身，外加它带的资源目录）。
    // 索引只认 jar：先找扩展名是 .jar 的那个，实在没有就用第一个存在的路径。
    private static Path firstPath(ModContainer container) {
        try {
            for (Path p : container.getOrigin().getPaths()) {
                if (p != null && Files.isRegularFile(p)) {
                    String name = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                    if (name.endsWith(".jar")) {
                        return p;
                    }
                }
            }
            for (Path p : container.getOrigin().getPaths()) {
                if (p != null) {
                    return p;
                }
            }
        } catch (Throwable ignored) {
            // 有些注入式模组没有真实路径
        }
        return null;
    }

    @Override
    public Path gameDir() {
        try {
            return FabricLoader.getInstance().getGameDir();
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Override
    public Object modEventBus() {
        // Fabric 没有"模组事件总线"这个概念，共享代码也用不到
        return null;
    }

    @Override
    public void init() {
        Loader.bind(this);
    }

    @Override
    public void onServerStopping(Runnable callback) {
        // 由 TickHook 一并挂，这里不用重复
    }

    public static TickHook tickHook(Runnable onStart, Runnable onTick, Runnable onStopping) {
        return new FabricTickHook(onStart, onTick, onStopping);
    }
}
