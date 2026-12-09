package dev.oba.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * 给别的模组用的上报接口。
 *
 * <pre>{@code
 * try {
 *     loadMyConfig();
 * } catch (Throwable t) {
 *     ObaApi.failure("mymod", t, "读配置 config/mymod.json 的时候");
 *     throw t;
 * }
 *
 * ObaApi.report("mymod")
 *        .warn("自定义配方没读到")
 *        .detail("recipes/mymod/custom.json 解析失败：第 12 行少一个逗号")
 *        .advice("这个文件是我生成的，删掉它就会重新生成")
 *        .suspect("config/mymod/recipes/custom.json")
 *        .send();
 * }</pre>
 *
 * <p>约定（很重要）：
 * <ul>
 *   <li>任何线程都能调，方法不会抛异常——调用方不用 try/catch。</li>
 *   <li>OBA 没装也不会挂：这里的类被拷进你的 jar 也能跑，只是没人接。</li>
 *   <li>只写「发生了什么」和「建议玩家做什么」，不要贴几万行日志，OBA 自己会看日志。</li>
 *   <li>同一条（模组 + 标题 + 详情）一次会话只记一次，循环里调也安全。</li>
 * </ul>
 *
 * <p>完整规范见游戏目录里的 {@code docs/mod-api.md}。
 */
public final class ObaApi {

    /** 接口版本。字段/方法只增不改，调用方可以按它判断。 */
    public static final String API_VERSION = "1";

    private ObaApi() {
    }

    /** OBA 在不在。装了就 true，被配置关掉 api.enabled 也还是 true，只是不再收。 */
    public static boolean available() {
        return true;
    }

    /** 开一条上报，链式写完调用 {@link Builder#send()}。 */
    public static Builder report(String modId) {
        return new Builder(modId);
    }

    /** 最常用的形式：一个异常加一句上下文。 */
    public static void failure(String modId, Throwable error, String context) {
        if (error == null) {
            return;
        }
        Builder b = report(modId).error(error.getClass().getSimpleName());
        String message = error.getMessage();
        b.detail((context == null || context.isBlank() ? "" : context + "：") + (message == null ? "(没有消息)" : message));
        List<String> frames = new ArrayList<>();
        StackTraceElement[] trace = error.getStackTrace();
        for (int i = 0; i < trace.length && frames.size() < 4; i++) {
            frames.add(trace[i].toString());
        }
        Throwable cause = error.getCause();
        if (cause != null && cause != error) {
            b.detailTail("Caused by " + cause.getClass().getName()
                    + (cause.getMessage() == null ? "" : ": " + cause.getMessage()));
        }
        b.suspect(frames);
        b.send();
    }

    /** 一行提示，连 Builder 都不想开的时候用。 */
    public static void note(String modId, String what) {
        report(modId).note(what).send();
    }

    /** 让 OBA 把已经收下的东西播到聊天栏（内部用；模组一般不需要调）。 */
    public static void sink(Consumer<String> consumer) {
        ExternalReports.sink(consumer);
    }

    public static final class Builder {
        private final String modId;
        private String title = "";
        private String detail = "";
        private String advice = "";
        private ExternalReports.Severity severity = ExternalReports.Severity.NOTE;
        private final List<String> suspects = new ArrayList<>();

        private Builder(String modId) {
            this.modId = modId == null || modId.isBlank() ? "unknown" : modId.trim();
        }

        public Builder note(String text) {
            this.severity = ExternalReports.Severity.NOTE;
            this.title = safe(text);
            return this;
        }

        public Builder warn(String text) {
            this.severity = ExternalReports.Severity.WARN;
            this.title = safe(text);
            return this;
        }

        public Builder error(String text) {
            this.severity = ExternalReports.Severity.ERROR;
            this.title = safe(text);
            return this;
        }

        public Builder fatal(String text) {
            this.severity = ExternalReports.Severity.FATAL;
            this.title = safe(text);
            return this;
        }

        public Builder detail(String text) {
            this.detail = safe(text);
            return this;
        }

        public Builder detailTail(String text) {
            this.detail = this.detail.isBlank() ? safe(text) : this.detail + "\n" + safe(text);
            return this;
        }

        public Builder advice(String text) {
            this.advice = safe(text);
            return this;
        }

        public Builder suspect(String text) {
            if (text != null && !text.isBlank() && suspects.size() < 8) {
                suspects.add(text.trim());
            }
            return this;
        }

        public Builder suspect(List<String> texts) {
            if (texts != null) {
                for (String t : texts) {
                    suspect(t);
                }
            }
            return this;
        }

        /** 真正登记。返回是否记下了（重复/超上限/被关掉都是 false）。 */
        public boolean send() {
            try {
                if (title.isBlank()) {
                    title = "(没有标题)";
                }
                ExternalReports.Entry entry = new ExternalReports.Entry(
                        System.currentTimeMillis(), modId, title, detail, advice, severity, List.copyOf(suspects));
                boolean ok = ExternalReports.add(entry);
                if (ok) {
                    System.out.println("[OBA] 收到 " + modId.toLowerCase(Locale.ROOT) + " 的自报：" + title);
                }
                return ok;
            } catch (Throwable t) {
                return false;
            }
        }

        private static String safe(String text) {
            if (text == null) {
                return "";
            }
            String t = text.strip();
            return t.length() > 4000 ? t.substring(0, 4000) : t;
        }
    }
}
