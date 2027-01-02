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
    /** 上一次画出来的底色：窗口没动、尺寸没变、底图没换就直接贴，省掉每次重画一遍缩放和压白。 */
    private BufferedImage cache;
    private int cacheW = -1;
    private int cacheH = -1;
    private BufferedImage cacheImg;
    private int cacheAtX = Integer.MIN_VALUE;
    private int cacheAtY = Integer.MIN_VALUE;

    FrostedPane(LayoutManager layout, boolean dark) {
        super(layout);
        this.dark = dark;
        setOpaque(true);
    }

    @Override
    protected void paintComponent(Graphics g) {
        BufferedImage img0 = GlassShell.backdrop();
        javax.swing.JComponent host0 = GlassShell.backdropHost();
        Point at0 = host0 == null ? null : SwingUtilities.convertPoint(this, 0, 0, host0);
        int ax = at0 == null ? 0 : at0.x;
        int ay = at0 == null ? 0 : at0.y;
        if (cache != null && cacheW == getWidth() && cacheH == getHeight()
                && cacheImg == img0 && cacheAtX == ax && cacheAtY == ay) {
            g.drawImage(cache, 0, 0, null);
            return;
        }
        BufferedImage built = paintToImage();
        cache = built;
        cacheW = getWidth();
        cacheH = getHeight();
        cacheImg = img0;
        cacheAtX = ax;
        cacheAtY = ay;
        g.drawImage(built, 0, 0, null);
    }

    /** 把底色画进一张跟面板一样大的图。 */
    private BufferedImage paintToImage() {
        int w = Math.max(1, getWidth());
        int h = Math.max(1, getHeight());
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        boolean drew = false;
        BufferedImage backdrop = GlassShell.backdrop();
        javax.swing.JComponent host = GlassShell.backdropHost();
        Rectangle rect = GlassShell.backdropRect();
        if (backdrop != null && host != null && rect != null) {
            Point at = SwingUtilities.convertPoint(this, 0, 0, host);
            double kx = backdrop.getWidth() / (double) rect.width;
            double ky = backdrop.getHeight() / (double) rect.height;
            int sx = (int) Math.floor((at.x - rect.x) * kx);
            int sy = (int) Math.floor((at.y - rect.y) * ky);
            int sw = Math.max(1, (int) Math.ceil(w * kx));
            int sh = Math.max(1, (int) Math.ceil(h * ky));
            // 窗口比底图大时（刚改完尺寸），越界的那几像素按边缘延伸，避免留黑边
            sx = clamp(sx, 0, Math.max(0, backdrop.getWidth() - 1));
            sy = clamp(sy, 0, Math.max(0, backdrop.getHeight() - 1));
            int ex = Math.min(backdrop.getWidth(), sx + sw);
            int ey = Math.min(backdrop.getHeight(), sy + sh);
            if (ex > sx && ey > sy) {
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2.drawImage(backdrop, 0, 0, w, h, sx, sy, ex, ey, null);
                drew = true;
            }
        }
        if (!drew) {
            g2.setColor(dark ? new Color(0x2C, 0x2C, 0x30) : new Color(0xF2, 0xF3, 0xF7));
            g2.fillRect(0, 0, w, h);
        }
        // 一层很淡的白/黑，把壁纸的细节压下去，正文才看得清
        g2.setColor(dark ? new Color(18, 18, 21, 150) : new Color(255, 255, 255, 206));
        g2.fillRect(0, 0, w, h);
        g2.dispose();
        return img;
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : Math.min(v, hi);
    }
}
