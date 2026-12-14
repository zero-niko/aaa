package com.hznu.library.ui.swing;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * 视觉规范：配色、字号、绘制工具。
 * 数值与设计文档 6.7 节一致，改一处即可全局生效。
 */
public final class Theme {

    private Theme() {
    }

    /* ---------------- 配色 ---------------- */
    public static final Color BG = new Color(0xF3F5F9);
    public static final Color CARD = Color.WHITE;
    public static final Color BORDER = new Color(0xE4E9F0);
    public static final Color TEXT = new Color(0x1F2A37);
    public static final Color MUTED = new Color(0x6B7785);
    public static final Color PRIMARY = new Color(0x1565C0);
    public static final Color PRIMARY_DK = new Color(0x1A237E);
    public static final Color PRIMARY_BG = new Color(0xEAF2FB);
    public static final Color ACCENT = new Color(0x00897B);
    public static final Color WARN = new Color(0xC77700);
    public static final Color DANGER = new Color(0xC62828);
    public static final Color SUCCESS = new Color(0x0F7B5F);
    public static final Color SIDEBAR = new Color(0x16233C);
    public static final Color SIDEBAR_TXT = new Color(0xAEB9CC);
    public static final Color SIDEBAR_ACTIVE = new Color(0x22314F);
    public static final Color ROW_ALT = new Color(0xFAFBFD);

    /* ---------------- 字体 ---------------- */
    private static final String CN = "微软雅黑";

    public static Font font(float size, int style) {
        return new Font(CN, style, Math.round(size));
    }

    public static final Font H1 = font(21, Font.BOLD);
    public static final Font H2 = font(14, Font.BOLD);
    public static final Font H3 = font(13, Font.BOLD);
    public static final Font BODY = font(12.5f, Font.PLAIN);
    public static final Font SMALL = font(11.5f, Font.PLAIN);
    public static final Font TINY = font(10.5f, Font.PLAIN);
    public static final Font KPI = font(27, Font.BOLD);
    public static final Font BTN = font(12, Font.BOLD);

    /** 开启抗锯齿：所有自绘组件都要调用 */
    public static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    /** 圆角矩形底盘（卡片、输入框、按钮共用） */
    public static void roundRect(Graphics2D g, Color fill, Color border, int w, int h, int radius) {
        g.setColor(fill);
        g.fillRoundRect(0, 0, w, h, radius, radius);
        if (border != null) {
            g.setColor(border);
            g.drawRoundRect(0, 0, w - 1, h - 1, radius, radius);
        }
    }

    /** 单行文字居中绘制 */
    public static void textCenter(Graphics2D g, String text, Font f, Color c, int w, int h) {
        g.setFont(f);
        g.setColor(c);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, (w - fm.stringWidth(text)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
    }

    /** 细分割线 */
    public static BasicStroke hairline() {
        return new BasicStroke(1f);
    }
}
