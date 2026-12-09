package dev.oba.companion;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.InputStream;
import java.util.List;

/**
 * 附属进程窗口用的字体：有爱魔兽圆体（可商用）。
 *
 * <p>两个字重都打进 jar 里，按屏幕缩放挑一个用：100% 缩放的屏上 Bold 的笔画会糊成一片，
 * 所以用 Medium；125% 以上物理像素多，Bold 反而更清楚。挑不到就用系统字体兜底——
 * 字体只是外观，不该成为窗口起不来的理由。</p>
 */
final class Fonts {

    private static final String REGULAR = "/fonts/youai-rounded-m.ttf";
    private static final String BOLD = "/fonts/youai-rounded-b.ttf";

    private static Font picked;
    private static boolean tried;

    private Fonts() {
    }

    /** 界面主字体，已经按当前屏幕缩放挑好字重。 */
    static synchronized Font ui() {
        if (!tried) {
            tried = true;
            picked = load();
        }
        return picked != null ? picked : fallback();
    }

    /** 是否成功装上了随包字体（致谢与调试信息要用）。 */
    static synchronized boolean bundled() {
        ui();
        return picked != null;
    }

    /** 按缩放挑字重，并把字号一并算好（返回的字体是 1 号，调用方 deriveFont 前先看 size()）。 */
    private static Font load() {
        String path = scale() >= 1.25 ? BOLD : REGULAR;
        try (InputStream in = Fonts.class.getResourceAsStream(path)) {
            if (in == null) {
                return null;
            }
            Font f = Font.createFont(Font.TRUETYPE_FONT, in);
            if (!GraphicsEnvironment.isHeadless()) {
                GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);
            }
            return f;
        } catch (Throwable t) {
            // 字体文件坏了、被裁剪的 JDK 没有 fontmanager——都退回系统字体
            return null;
        }
    }

    /** 当前屏幕的缩放比；拿不到就当 1.0。 */
    static double scale() {
        try {
            if (GraphicsEnvironment.isHeadless()) {
                return 1.0;
            }
            java.awt.GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration();
            return gc.getDefaultTransform().getScaleX();
        } catch (Throwable t) {
            return 1.0;
        }
    }

    private static Font fallback() {
        List<String> names = List.of("Microsoft YaHei UI", "Microsoft YaHei", "Segoe UI", "Dialog");
        java.util.Set<String> have = new java.util.HashSet<>();
        for (String n : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()) {
            have.add(n);
        }
        for (String n : names) {
            if (have.contains(n)) {
                return new Font(n, Font.PLAIN, 13);
            }
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    }
}
