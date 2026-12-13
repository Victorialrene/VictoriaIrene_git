package com.rhodesterminal.client.render;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * 8 个内置头像：纯代码绘制的圆形像素徽章，不需要任何贴图。
 * 以后想换成真正的图片头像，只要改 draw() 用 g.blit(...) 画 PNG 即可。
 */
public final class Avatars {
    private Avatars() {}

    public static final int COUNT = 8;

    private static final int[] BG = {0xFF2B2B2B, 0xFFE6E6E6, 0xFF1F3A4D, 0xFFF0C24B, 0xFFD94A4A, 0xFF2E7D7A, 0xFF5B3E8E, 0xFF101010};
    private static final int[] FG = {0xFFF2F2F2, 0xFF222222, 0xFF7FD4FF, 0xFF3A2A00, 0xFFFFFFFF, 0xFFDFF7F5, 0xFFF5D76E, 0xFF4CFF7A};
    private static final String[] KEYS = {"cat", "rabbit", "originium", "star", "medic", "wave", "crown", "terminal"};

    private static final String[][] PATTERNS = {
        {"#......#", "##....##", "########", "##.##.##", "########", "###..###", ".######.", "..####.."},
        {".#....#.", ".#....#.", ".##..##.", ".######.", "##.##.##", "########", ".##..##.", "..####.."},
        {"...##...", "..####..", ".##..##.", "##....##", "##....##", ".##..##.", "..####..", "...##..."},
        {"...##...", "...##...", "########", ".######.", "..####..", ".##..##.", "##....##", "#......#"},
        {"...##...", "...##...", "...##...", "########", "########", "...##...", "...##...", "...##..."},
        {"........", ".##..##.", "#..##..#", "........", ".##..##.", "#..##..#", "........", "........"},
        {"........", "#..##..#", "##.##.##", "########", "########", ".######.", ".######.", "........"},
        {"........", ".#......", "..#.....", "...#....", "..#.....", ".#..####", "........", "........"},
    };

    public static Component name(int id) {
        return Component.translatable("avatar.rhodesterminal." + KEYS[Math.floorMod(id, COUNT)]);
    }

    /** 在 (cx, cy) 画一个半径为 radius 的头像；ringColor 为 0 时不画外圈。 */
    public static void draw(GuiGraphics g, float cx, float cy, float radius, int id, int ringColor) {
        id = Math.floorMod(id, COUNT);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(radius / 16f, radius / 16f, 1f);
        if (ringColor != 0) Ui.circle(g, 19, ringColor);
        Ui.circle(g, 16, BG[id]);
        String[] p = PATTERNS[id];
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                if (p[row].charAt(col) == '#') {
                    int x = -8 + col * 2, y = -8 + row * 2;
                    g.fill(x, y, x + 2, y + 2, FG[id]);
                }
            }
        }
        g.pose().popPose();
    }
}
