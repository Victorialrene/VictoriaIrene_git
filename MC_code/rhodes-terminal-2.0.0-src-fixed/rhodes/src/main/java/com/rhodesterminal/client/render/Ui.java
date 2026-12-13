package com.rhodesterminal.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.rhodesterminal.RhodesTerminal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * 绘图工具。圆、圆角、Logo 都用启动时生成的抗锯齿白色贴图再染色绘制，边缘平滑。
 */
public final class Ui {
    private Ui() {}

    // ---- 配色（参考 RICC 截图）
    public static final int TEAL = 0xFF22C7C9;
    public static final int TEAL_DARK = 0xFF16A6A8;
    public static final int TEAL_SOFT = 0xFFDDF6F6;
    public static final int INK = 0xFF1C1D1F;
    public static final int TEXT = 0xFF2A2B2D;
    public static final int GRAY = 0xFF8C9094;
    public static final int LIGHT = 0xFFB9BDC1;
    public static final int CARD = 0xFFFFFFFF;
    public static final int FIELD = 0xFFF1F3F4;
    public static final int RED = 0xFFE5484D;

    private static final int TEX = 256;
    private static ResourceLocation disc, logo;

    private static void ensure() {
        if (disc != null) return;
        disc = make("shape/disc", Ui::discAlpha);
        logo = make("shape/logo", Ui::logoAlpha);
    }

    private interface AlphaFn { float at(float x, float y); }

    private static ResourceLocation make(String path, AlphaFn fn) {
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, TEX, TEX, false);
        for (int y = 0; y < TEX; y++) {
            for (int x = 0; x < TEX; x++) {
                // 4×4 超采样
                float sum = 0;
                for (int sy = 0; sy < 4; sy++) for (int sx = 0; sx < 4; sx++) sum += fn.at(x + (sx + 0.5f) / 4f, y + (sy + 0.5f) / 4f);
                int a = Math.round(sum / 16f * 255f);
                img.setPixelRGBA(x, y, (a << 24) | 0xFFFFFF);
            }
        }
        DynamicTexture t = new DynamicTexture(img);
        t.setFilter(true, false);
        ResourceLocation loc = RhodesTerminal.id(path);
        Minecraft.getInstance().getTextureManager().register(loc, t);
        return loc;
    }

    private static float discAlpha(float x, float y) {
        float dx = x - 128, dy = y - 128;
        return dx * dx + dy * dy <= 127f * 127f ? 1f : 0f;
    }

    /** RICC 标志：一个圆环 + 右上角的小圆点 + 向左下甩出的尾巴。 */
    private static float logoAlpha(float x, float y) {
        float cx = 116, cy = 112;
        float d = (float) Math.hypot(x - cx, y - cy);
        if (d <= 74 && d >= 42) return 1f;
        if (Math.hypot(x - 206, y - 40) <= 20) return 1f;
        // 尾巴：从圆环右下 (150,170) 到左下 (40,226) 的胶囊
        float ax = 150, ay = 166, bx = 36, by = 224, r = 17;
        float vx = bx - ax, vy = by - ay;
        float t = Math.max(0, Math.min(1, ((x - ax) * vx + (y - ay) * vy) / (vx * vx + vy * vy)));
        float px = ax + vx * t - x, py = ay + vy * t - y;
        return px * px + py * py <= r * r ? 1f : 0f;
    }

    // ------------------------------------------------------------------ 基础

    public static int alpha(int argb, float a) {
        int base = (argb >>> 24) & 0xFF;
        int na = Math.max(0, Math.min(255, Math.round(base * a)));
        return (na << 24) | (argb & 0x00FFFFFF);
    }

    public static int mix(int c1, int c2, float t) {
        t = Math.max(0, Math.min(1, t));
        int a = Math.round(((c1 >>> 24) & 255) * (1 - t) + ((c2 >>> 24) & 255) * t);
        int r = Math.round(((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
        int g = Math.round(((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
        int b = Math.round((c1 & 255) * (1 - t) + (c2 & 255) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static float easeOut(float x) {
        x = Math.max(0f, Math.min(1f, x));
        return 1f - (1f - x) * (1f - x) * (1f - x);
    }

    public static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** 用 argb 给后续贴图染色。 */
    private static void tint(GuiGraphics g, int argb) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(((argb >> 16) & 255) / 255f, ((argb >> 8) & 255) / 255f, (argb & 255) / 255f, ((argb >>> 24) & 255) / 255f);
    }

    private static void untint(GuiGraphics g) {
        g.setColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    // ------------------------------------------------------------------ 形状

    /** 实心圆（支持小数坐标）。 */
    public static void disc(GuiGraphics g, float cx, float cy, float r, int argb) {
        if ((argb >>> 24) == 0 || r <= 0) return;
        ensure();
        tint(g, argb);
        g.pose().pushPose();
        g.pose().translate(cx - r, cy - r, 0);
        g.pose().scale(r * 2 / TEX, r * 2 / TEX, 1f);
        g.blit(disc, 0, 0, 0, 0, TEX, TEX, TEX, TEX);
        g.pose().popPose();
        untint(g);
    }

    /** 抗锯齿圆角矩形。 */
    public static void roundRect(GuiGraphics g, int x, int y, int w, int h, int r, int argb) {
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) { g.fill(x, y, x + w, y + h, argb); return; }
        ensure();
        int half = TEX / 2;
        tint(g, argb);
        g.blit(disc, x, y, r, r, 0f, 0f, half, half, TEX, TEX);
        g.blit(disc, x + w - r, y, r, r, half, 0f, half, half, TEX, TEX);
        g.blit(disc, x, y + h - r, r, r, 0f, half, half, half, TEX, TEX);
        g.blit(disc, x + w - r, y + h - r, r, r, half, half, half, half, TEX, TEX);
        untint(g);
        g.fill(x + r, y, x + w - r, y + r, argb);
        g.fill(x, y + r, x + w, y + h - r, argb);
        g.fill(x + r, y + h - r, x + w - r, y + h, argb);
    }

    /** 只有上面两个角是圆的。 */
    public static void roundTop(GuiGraphics g, int x, int y, int w, int h, int r, int argb) {
        r = Math.max(0, Math.min(r, Math.min(w / 2, h)));
        if (r == 0) { g.fill(x, y, x + w, y + h, argb); return; }
        ensure();
        int half = TEX / 2;
        tint(g, argb);
        g.blit(disc, x, y, r, r, 0f, 0f, half, half, TEX, TEX);
        g.blit(disc, x + w - r, y, r, r, half, 0f, half, half, TEX, TEX);
        untint(g);
        g.fill(x + r, y, x + w - r, y + r, argb);
        g.fill(x, y + r, x + w, y + h, argb);
    }

    /** 1 像素空心矩形边框。 */
    public static void outline(GuiGraphics g, int x, int y, int w, int h, int argb) {
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) return;
        g.fill(x, y, x + w, y + 1, argb);
        g.fill(x, y + h - 1, x + w, y + h, argb);
        g.fill(x, y + 1, x + 1, y + h - 1, argb);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
    }

    /** 柔和投影：几层逐渐扩大的半透明圆角矩形。 */
    public static void shadow(GuiGraphics g, int x, int y, int w, int h, int r, float strength) {
        for (int i = 3; i >= 1; i--) {
            roundRect(g, x - i + 1, y - i + 3, w + (i - 1) * 2, h + (i - 1) * 2, r + i, alpha(0x14000000, strength));
        }
    }

    /** RICC 标志，size 为整体边长。 */
    public static void logo(GuiGraphics g, float cx, float cy, float size, int argb) {
        ensure();
        tint(g, argb);
        g.pose().pushPose();
        g.pose().translate(cx - size / 2, cy - size / 2, 0);
        g.pose().scale(size / TEX, size / TEX, 1f);
        g.blit(logo, 0, 0, 0, 0, TEX, TEX, TEX, TEX);
        g.pose().popPose();
        untint(g);
    }

    /** 贴图（支持小数坐标，开混合）。 */
    public static void image(GuiGraphics g, ResourceLocation tex, float x, float y, float w, float h,
                             float u, float v, int uw, int vh, int texW, int texH, float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (alpha < 1f) g.setColor(1f, 1f, 1f, alpha);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(w / uw, h / vh, 1f);
        g.blit(tex, 0, 0, uw, vh, u, v, uw, vh, texW, texH);
        g.pose().popPose();
        if (alpha < 1f) g.setColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    /** 以 cover 方式把整张图填进 w×h（裁掉多余部分）。 */
    public static void imageCover(GuiGraphics g, ResourceLocation tex, int texW, int texH, float x, float y, float w, float h, float alpha) {
        float target = h / w, src = texH / (float) texW;
        int u = 0, v = 0, uw = texW, vh = texH;
        if (src > target) { vh = Math.max(1, Math.round(texW * target)); v = (texH - vh) / 2; }
        else { uw = Math.max(1, Math.round(texH / target)); u = (texW - uw) / 2; }
        image(g, tex, x, y, w, h, u, v, uw, vh, texW, texH, alpha);
    }

    /** 竖直渐变。 */
    public static void vGradient(GuiGraphics g, int x, int y, int w, int h, int top, int bottom) {
        g.fillGradient(x, y, x + w, y + h, top, bottom);
    }

    /** 返回箭头 ←，以 (x, cy) 为左端点。 */
    public static void backArrow(GuiGraphics g, int x, int cy, int len, int color) {
        g.fill(x + 1, cy, x + len, cy + 2, color);
        for (int i = 0; i < 6; i++) {
            g.fill(x + i, cy - i, x + i + 2, cy - i + 2, color);
            g.fill(x + i, cy + i, x + i + 2, cy + i + 2, color);
        }
    }

    /** 加号。 */
    public static void plus(GuiGraphics g, int cx, int cy, int half, int thick, int color) {
        g.fill(cx - half, cy - thick / 2, cx + half, cy - thick / 2 + thick, color);
        g.fill(cx - thick / 2, cy - half, cx - thick / 2 + thick, cy + half, color);
    }

    /** 小叉号 ×。 */
    public static void cross(GuiGraphics g, int cx, int cy, int half, int color) {
        for (int i = -half; i <= half; i++) {
            g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, color);
            g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, color);
        }
    }

    /** 评论气泡图标。 */
    public static void bubble(GuiGraphics g, int x, int y, int color) {
        roundRect(g, x, y, 11, 8, 3, color);
        roundRect(g, x + 1, y + 1, 9, 6, 2, 0xFFFFFFFF);
        g.fill(x + 2, y + 8, x + 4, y + 10, color);
    }
}
