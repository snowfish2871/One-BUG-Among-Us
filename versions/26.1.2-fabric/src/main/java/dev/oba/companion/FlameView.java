// 火焰图控件：把 LagExport 铺好的行直接画成一排排色块。
//
// 只做两件事：按千分比算横向像素、宽度够就写字。不做缩放拖拽——
// 这里的目标是「一眼看出哪一层的哪一块最宽」，不是做一个 profiler UI。
package dev.oba.companion;

import dev.oba.prof.LagExport;

import javax.swing.JComponent;
import javax.swing.ToolTipManager;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.util.List;

final class FlameView extends JComponent {

    private static final int ROW_HEIGHT = 20;
    private static final int GAP = 8;
    private static final int LEFT = 12;

    private final List<LagExport.Row> rows;
    private final long total;
    private final String summary;
    private final boolean dark;
    private final Font font;
    private int hover = -1;

    FlameView(List<LagExport.Row> rows, long total, String summary, boolean dark, Font base) {
        this.rows = rows;
        this.total = total;
        this.summary = summary;
        this.dark = dark;
        this.font = base.deriveFont(11f);
        setOpaque(false);
        ToolTipManager.sharedInstance().registerComponent(this);
        addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int idx = indexAt(e.getY());
                if (idx != hover) {
                    hover = idx;
                    repaint();
                }
            }
        });
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                hover = -1;
                repaint();
            }
        });
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        int idx = indexAt(e.getY());
        if (idx < 0) {
            return null;
        }
        LagExport.Row r = rows.get(idx);
        long pct = total <= 0L ? 0L : Math.round(r.count() * 100.0 / total);
        return r.label() + " · " + r.count() + " 样本 · " + pct + "%";
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(900, Math.max(120, rows.size() * ROW_HEIGHT + 40));
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(320, 120);
    }

    private int indexAt(int y) {
        int idx = (y - 26) / ROW_HEIGHT;
        return idx >= 0 && idx < rows.size() ? idx : -1;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(font.deriveFont(Font.PLAIN, 11f));
            g.setColor(dark ? new Color(226, 229, 236) : new Color(60, 64, 72));
            g.drawString(summary, LEFT, 16);

            int width = getWidth() - LEFT * 2;
            int y = 26;
            for (int i = 0; i < rows.size(); i++) {
                LagExport.Row r = rows.get(i);
                int x = LEFT + (int) Math.round(r.offset() / 1000.0 * width);
                int w = Math.max(1, (int) Math.round(r.width() / 1000.0 * width));
                Color fill = color(r.depth(), i == hover);
                g.setColor(fill);
                g.fillRoundRect(x, y + 1, Math.max(1, w - 1), ROW_HEIGHT - 3, 4, 4);
                if (w > 60) {
                    g.setColor(dark ? new Color(24, 26, 30) : new Color(28, 30, 34));
                    FontMetrics fm = g.getFontMetrics();
                    String label = r.label();
                    int max = w - 12;
                    if (fm.stringWidth(label) > max) {
                        while (label.length() > 1 && fm.stringWidth(label + "…") > max) {
                            label = label.substring(0, label.length() - 1);
                        }
                        label = label + "…";
                    }
                    g.drawString(label, x + 6, y + ROW_HEIGHT - 6);
                }
                y += ROW_HEIGHT;
            }
            if (rows.size() <= 1) {
                g.setColor(dark ? new Color(160, 164, 172) : new Color(120, 124, 132));
                g.drawString("还没有样本：让服务器跑一会儿再来导出。", LEFT, 60);
            }
        } finally {
            g.dispose();
        }
    }

    private static Color color(int depth, boolean hover) {
        Color[] palette = {
                new Color(96, 132, 214),
                new Color(242, 168, 88),
                new Color(112, 196, 132),
                new Color(214, 132, 196),
                new Color(120, 196, 214),
                new Color(200, 200, 120),
        };
        Color base = palette[Math.max(0, depth) % palette.length];
        if (!hover) {
            return base;
        }
        return base.brighter();
    }
}
