package dev.oba.companion;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * 玻璃底色上的内容面板。
 *
 * <p>逐像素透明的窗口有个坑：Swing 画到透明缓冲上，没人负责擦底色，
 * 于是滚动或切页之后旧像素会留在屏幕上（实机反馈的「拖影/重影」）。
 * 这个面板把自己那块模糊底图重新画一遍，再压一层很淡的白，
 * 于是它是不透明组件，每次重绘都把整块区域擦干净，视觉上和玻璃还是一体的。</p>
 */
final class FrostedPane extends JPanel {

    private final boolean dark;

    FrostedPane(LayoutManager layout, boolean dark) {
        super(layout);
        this.dark = dark;
        setOpaque(true);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        boolean drew = false;
        BufferedImage img = GlassShell.backdrop();
        javax.swing.JComponent host = GlassShell.backdropHost();
        Rectangle rect = GlassShell.backdropRect();
        if (img != null && host != null && rect != null) {
            Point at = SwingUtilities.convertPoint(this, 0, 0, host);
            double kx = img.getWidth() / (double) rect.width;
            double ky = img.getHeight() / (double) rect.height;
            int sx = (int) Math.floor((at.x - rect.x) * kx);
            int sy = (int) Math.floor((at.y - rect.y) * ky);
            int sw = Math.max(1, (int) Math.ceil(getWidth() * kx));
            int sh = Math.max(1, (int) Math.ceil(getHeight() * ky));
            // 窗口比底图大时（刚改完尺寸），越界的那几像素按边缘延伸，避免留黑边
            sx = clamp(sx, 0, Math.max(0, img.getWidth() - 1));
            sy = clamp(sy, 0, Math.max(0, img.getHeight() - 1));
            int ex = Math.min(img.getWidth(), sx + sw);
            int ey = Math.min(img.getHeight(), sy + sh);
            if (ex > sx && ey > sy) {
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2.drawImage(img, 0, 0, getWidth(), getHeight(), sx, sy, ex, ey, null);
                drew = true;
            }
        }
        if (!drew) {
            g2.setColor(dark ? new Color(0x2C, 0x2C, 0x30) : new Color(0xF2, 0xF3, 0xF7));
            g2.fillRect(0, 0, getWidth(), getHeight());
        }
        // 一层很淡的白/黑，把壁纸的细节压下去，正文才看得清
        g2.setColor(dark ? new Color(18, 18, 21, 150) : new Color(255, 255, 255, 206));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : Math.min(v, hi);
    }
}
