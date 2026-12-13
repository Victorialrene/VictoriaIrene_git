package com.rhodesterminal.client.render;

import com.rhodesterminal.client.image.RemoteImages;
import net.minecraft.client.gui.GuiGraphics;

/** 圆形头像：有自定义图片就画图片，否则画青色圆底 + 白色 RICC 标志（截图里的默认头像）。 */
public final class Avatars {
    private Avatars() {}

    public static void draw(GuiGraphics g, float cx, float cy, float r, String hash, int ringColor) {
        if (ringColor != 0) Ui.disc(g, cx, cy, r + 1.5f, ringColor);
        RemoteImages.Img img = hash == null || hash.isEmpty() ? null : RemoteImages.get(hash);
        if (img != null && img.ready()) {
            Ui.image(g, img.avatarTex, cx - r, cy - r, r * 2, r * 2, 0, 0, 128, 128, 128, 128, 1f);
        } else {
            Ui.disc(g, cx, cy, r, img != null && !img.failed() ? Ui.LIGHT : Ui.TEAL);
            Ui.logo(g, cx + r * 0.04f, cy + r * 0.02f, r * 1.25f, 0xFFFFFFFF);
        }
    }

    public static void draw(GuiGraphics g, float cx, float cy, float r, String hash) {
        draw(g, cx, cy, r, hash, 0);
    }
}
