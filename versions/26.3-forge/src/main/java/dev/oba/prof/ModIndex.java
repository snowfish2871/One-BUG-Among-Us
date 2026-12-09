package dev.oba.prof;

import dev.oba.loader.LoadedMod;
import dev.oba.loader.Loader;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * 类名到模组 id 的映射。
 *
 * <p>三层，从准到糙：</p>
 * <ol>
 *   <li>类的 {@code ProtectionDomain} 给出 jar 路径，jar 文件名对回模组 id。多数情况下走到这里就够了；</li>
 *   <li>失败时按「类名里是否出现模组 id」猜一发，例如 {@code snownee.jade.*} 对 {@code jade}、{@code net.blay09.mods.balm.*} 对 {@code balm}；</li>
 *   <li>都没中就记一次 miss，结论里明说「有 N 个帧没认出来」，不硬凑。</li>
 * </ol>
 *
 * <p>不按 {@code ClassLoader} 区分：模组几乎都挂在同一个加载器上，按它分组等于没分。
 * 映射按类名缓存在 {@code ConcurrentHashMap} 里，同一个类只算一次。</p>
 *
 * <p>路径处理刻意不走 {@link Path#getFileName()}：NeoForge 会把 jar-in-jar 里的模组报成
 * zip 文件系统里的路径，那里调 {@code getFileName} 是安全的，但别的地方调 {@code toFile()} 会炸，
 * 所以这里统一从字符串上截最后一段。</p>
 */
public final class ModIndex {

    /** 一个栈帧归属到的模组。{@code guessed} 表示是猜出来的，报告里会降权。 */
    public record ModFrame(String modId, String className, String method, boolean guessed) {
        public String display() {
            return modId + " · " + simple(className) + "." + method;
        }
    }

    private final Map<String, String> jarToMod = new ConcurrentHashMap<>();
    private final Map<String, String> classCache = new ConcurrentHashMap<>();
    private final LongAdder exact = new LongAdder();
    private final LongAdder guessed = new LongAdder();
    private final LongAdder missing = new LongAdder();
    private volatile int jars;
    private volatile int mods;

    /** 从加载器给的清单重建映射。索引本身很轻：只记 jar 文件名与模组 id，不打开任何 jar。 */
    public void rebuild() {
        jarToMod.clear();
        classCache.clear();
        exact.reset();
        guessed.reset();
        missing.reset();
        List<LoadedMod> mods;
        try {
            mods = Loader.env().mods();
        } catch (Throwable t) {
            mods = List.of();
        }
        if (mods != null) {
            for (LoadedMod m : mods) {
                if (m == null || m.modId() == null) {
                    continue;
                }
                String name = fileName(m.file());
                if (name.isEmpty()) {
                    continue;
                }
                jarToMod.putIfAbsent(name, m.modId());
            }
        }
        jars = jarToMod.size();
        this.mods = new java.util.HashSet<>(jarToMod.values()).size();
    }

    public int jars() {
        return jars;
    }

    public int mods() {
        return mods;
    }

    public long exact() {
        return exact.sum();
    }

    public long guessed() {
        return guessed.sum();
    }

    public long missing() {
        return missing.sum();
    }

    /** 栈里第一个属于模组的帧；{@code dev.oba.*} 与 JDK 自己的帧不算。 */
    public ModFrame firstModFrame(StackTraceElement[] stack) {
        if (stack == null) {
            return null;
        }
        for (StackTraceElement e : stack) {
            String cls = e.getClassName();
            if (skip(cls)) {
                continue;
            }
            Resolved r = resolve(cls);
            if (r != null) {
                return new ModFrame(r.modId, cls, e.getMethodName(), r.guessed);
            }
        }
        return null;
    }

    /**
     * 把整条栈折成「模组链」，最多 {@code limit} 个不同的模组，用 ← 连接。
     * 相邻重复的模组合并掉，否则一条 {@code net.minecraft.*} 中间的模组帧会被写很多遍。
     */
    public String modPath(StackTraceElement[] stack, int limit) {
        if (stack == null || limit <= 0) {
            return "";
        }
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        for (StackTraceElement e : stack) {
            String cls = e.getClassName();
            if (skip(cls)) {
                continue;
            }
            Resolved r = resolve(cls);
            if (r == null) {
                continue;
            }
            ids.add(r.modId);
            if (ids.size() >= limit) {
                break;
            }
        }
        return String.join(" <- ", new ArrayList<>(ids));
    }

    /** 清掉缓存（重扫模组目录后调用）。 */
    public void clear() {
        classCache.clear();
    }

    private record Resolved(String modId, boolean guessed) {
    }

    private Resolved resolve(String className) {
        if (className == null || className.isEmpty()) {
            return null;
        }
        String cached = classCache.get(className);
        if (cached != null) {
            return "*".equals(cached) ? null : new Resolved(cached, false);
        }
        Resolved found = byProtectionDomain(className);
        if (found != null) {
            exact.increment();
            classCache.put(className, found.modId);
            return found;
        }
        Resolved guess = byName(className);
        if (guess != null) {
            guessed.increment();
            classCache.put(className, guess.modId);
            return guess;
        }
        missing.increment();
        if (classCache.size() < 200_000) {
            classCache.put(className, "*");
        }
        return null;
    }

    private Resolved byProtectionDomain(String className) {
        try {
            Class<?> cls = Class.forName(className, false, ModIndex.class.getClassLoader());
            java.security.ProtectionDomain pd = cls.getProtectionDomain();
            if (pd == null || pd.getCodeSource() == null || pd.getCodeSource().getLocation() == null) {
                return null;
            }
            String name = fileNameFromUrl(pd.getCodeSource().getLocation().toString());
            if (name.isEmpty()) {
                return null;
            }
            String modId = jarToMod.get(name);
            return modId == null ? null : new Resolved(modId, false);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 猜：类名里出现某个模组 id 就算。只有长度 ≥3 的 id 才参与，太短的（比如 {@code jei} 之外的 {@code api}）
     * 会误伤太多；按 id 长度从长到短匹配，避免 {@code create} 抢走 {@code createaddition} 的类。
     */
    private Resolved byName(String className) {
        String lower = className.toLowerCase(Locale.ROOT);
        String best = null;
        for (String modId : jarToMod.values()) {
            String id = modId.toLowerCase(Locale.ROOT).replace("_", "");
            if (id.length() < 3) {
                continue;
            }
            if (lower.contains(id) && (best == null || id.length() > best.length())) {
                best = id;
            }
        }
        if (best == null) {
            return null;
        }
        for (String modId : jarToMod.values()) {
            if (modId.toLowerCase(Locale.ROOT).replace("_", "").equals(best)) {
                return new Resolved(modId, true);
            }
        }
        return new Resolved(best, true);
    }

    private static boolean skip(String cls) {
        if (cls == null) {
            return true;
        }
        return cls.startsWith("dev.oba.")
                || cls.startsWith("java.")
                || cls.startsWith("jdk.")
                || cls.startsWith("sun.")
                || cls.startsWith("com.sun.")
                || cls.startsWith("net.minecraft.")
                || cls.startsWith("net.neoforged.")
                || cls.startsWith("net.minecraftforge.")
                || cls.startsWith("net.fabricmc.")
                || cls.startsWith("org.spongepowered.");
    }

    private static String simple(String className) {
        int i = className.lastIndexOf('.');
        return i < 0 ? className : className.substring(i + 1);
    }

    /** 只取文件名：{@code C:\x\mods\jade.jar} → {@code jade.jar}；zip 里的路径也能处理。 */
    private static String fileName(Path file) {
        return file == null ? "" : fileNameFromUrl(file.toString());
    }

    private static String fileNameFromUrl(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String s = raw;
        int scheme = s.indexOf("!/");
        if (scheme >= 0) {
            s = s.substring(scheme + 2);
        }
        int q = s.indexOf('?');
        if (q >= 0) {
            s = s.substring(0, q);
        }
        int cut = Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\'));
        if (cut >= 0) {
            s = s.substring(cut + 1);
        }
        return s.toLowerCase(Locale.ROOT);
    }
}
