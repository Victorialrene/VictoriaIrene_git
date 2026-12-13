package com.rhodesterminal.client.render;

import net.minecraft.client.gui.GuiGraphics;

/** 一些小绘图工具：圆角矩形、圆、描边。 */
public final class Ui {
    private Ui() {}

    public static void roundRect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) { g.fill(x, y, x + w, y + h, color); return; }
        for (int i = 0; i < r; i++) {
            float dy = r - i - 0.5f;
            int inset = r - Math.round((float) Math.sqrt(r * r - dy * dy));
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        g.fill(x, y + r, x + w, y + h - r, color);
    }

    public static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** 以 (0,0) 为圆心、半径 r 的扫描线实心圆（坐标为当前 pose 下的单位）。 */
    public static void circle(GuiGraphics g, int r, int color) {
        for (int y = -r; y < r; y++) {
            float dy = y + 0.5f;
            int hw = Math.round((float) Math.sqrt(r * r - dy * dy));
            if (hw > 0) g.fill(-hw, y, hw, y + 1, color);
        }
    }

    /** 在颜色上乘一个透明度。 */
    public static int alpha(int argb, float a) {
        int base = (argb >>> 24) & 0xFF;
        int na = Math.max(0, Math.min(255, Math.round(base * a)));
        return (na << 24) | (argb & 0x00FFFFFF);
    }

    public static float easeOut(float x) {
        x = Math.max(0f, Math.min(1f, x));
        return 1f - (1f - x) * (1f - x) * (1f - x);
    }
}
