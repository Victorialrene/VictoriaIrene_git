package com.rhodesterminal.client.screen;

import com.rhodesterminal.client.ClientPayloadHandler;
import com.rhodesterminal.client.RhodesTerminalClient;
import com.rhodesterminal.client.render.Fonts;
import com.rhodesterminal.client.render.FlowGrid;
import com.rhodesterminal.client.render.Ui;
import com.rhodesterminal.client.widget.TextArea;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 所有终端界面的父类：流动网格背景、左上角 RICC 标题胶囊（带返回箭头）、顶部提示气泡、从黑屏淡入。
 */
public abstract class TerminalScreen extends Screen implements ClientPayloadHandler.Listener {
    private static final long FADE_MS = 450, TOAST_MS = 2200;
    protected final long openedAt = Util.getMillis();

    private Component toastText;
    private boolean toastOk = true;
    private long toastAt;

    // 标题胶囊的位置
    protected static final int HEADER_X = 8, HEADER_Y = 8, HEADER_H = 30;
    private int headerW = 190;

    protected TerminalScreen(Component title) {
        super(title);
    }

    protected float sinceOpen() {
        return (Util.getMillis() - openedAt) / 1000f;
    }

    /** 左上角箭头：默认关闭界面，子界面覆盖成“返回上一页”。 */
    protected void onBack() {
        onClose();
    }

    // ------------------------------------------------------------------ 背景

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        FlowGrid.render(g, width, height, FlowGrid.time());
        int c = 0x55000000;
        g.drawString(font, Fonts.monoSmall("LINK UP AND LIVE REAL."), 10, height - 30, c, false);
        g.drawString(font, Fonts.monoSmall("INTRODUCING THE RHODES ISLAND COMMUNICATION CHANNEL (RICC)."), 10, height - 22, c, false);
        g.drawString(font, Fonts.monoSmall("ACCESS NOW"), 10, height - 14, c, false);
        g.drawString(font, Fonts.mono(">:D"), width - 30, height / 2 + 30, 0x33000000, false);
    }

    // ------------------------------------------------------------------ 标题胶囊

    protected void renderHeader(GuiGraphics g, int mx, int my) {
        Component l1 = Fonts.mono("Rhodes Island");
        Component l2 = Fonts.mono("Communication Channel.");
        int textX = 82;
        headerW = textX + Math.max(font.width(l1), font.width(l2)) + 14;
        int x = HEADER_X, y = HEADER_Y;
        Ui.shadow(g, x, y, headerW, HEADER_H, HEADER_H / 2, 1f);
        Ui.roundRect(g, x, y, headerW, HEADER_H, HEADER_H / 2, Ui.CARD);
        boolean hoverBack = Ui.in(mx, my, x, y, 40, HEADER_H);
        if (hoverBack) Ui.disc(g, x + 20, y + HEADER_H / 2f, 11, 0xFFF0F2F3);
        Ui.backArrow(g, x + 12, y + HEADER_H / 2 - 1, 17, Ui.INK);
        Ui.logo(g, x + 54, y + HEADER_H / 2f, 20, Ui.TEAL);
        g.drawString(font, Fonts.mono("-/"), x + 67, y + 11, Ui.INK, false);
        g.drawString(font, l1, x + textX, y + 6, Ui.INK, false);
        g.drawString(font, l2, x + textX, y + 16, Ui.INK, false);
    }

    protected boolean headerBackHit(double mx, double my) {
        return Ui.in(mx, my, HEADER_X, HEADER_Y, 40, HEADER_H);
    }

    /** 点击标题胶囊中间的标志区域（动态页用来刷新）。 */
    protected boolean headerLogoHit(double mx, double my) {
        return Ui.in(mx, my, HEADER_X + 40, HEADER_Y, headerW - 40, HEADER_H);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && headerBackHit(mx, my)) {
            onBack();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    // ------------------------------------------------------------------ 提示气泡

    public void toast(Component text, boolean ok) {
        toastText = Fonts.bold(text);
        toastOk = ok;
        toastAt = Util.getMillis();
    }

    @Override
    public void onNotice(String key, boolean ok) {
        toast(Component.translatable("notice.rhodesterminal." + key), ok);
    }

    protected void renderToast(GuiGraphics g) {
        if (toastText == null) return;
        long dt = Util.getMillis() - toastAt;
        if (dt > TOAST_MS) { toastText = null; return; }
        float in = Ui.easeOut(dt / 220f);
        float out = dt > TOAST_MS - 300 ? 1f - (dt - (TOAST_MS - 300)) / 300f : 1f;
        float a = Math.max(0f, Math.min(in, out));
        int tw = font.width(toastText);
        int w = tw + 44, h = 26;
        int x = (width - w) / 2, y = 10 + Math.round((1f - in) * -12);
        int accent = toastOk ? Ui.TEAL : Ui.RED;
        // 外发光
        for (int i = 4; i >= 1; i--) Ui.roundRect(g, x - i * 2, y - i * 2, w + i * 4, h + i * 4, h / 2 + i * 2, Ui.alpha(accent, a * 0.09f));
        Ui.roundRect(g, x, y, w, h, h / 2, Ui.alpha(0xFFFFFFFF, a));
        Ui.disc(g, x + 13, y + h / 2f, 9, Ui.alpha(accent, a));
        Ui.logo(g, x + 13, y + h / 2f, 12, Ui.alpha(0xFFFFFFFF, a));
        g.drawString(font, toastText, x + 28, y + (h - 8) / 2, Ui.alpha(Ui.INK, Math.max(a, 0.02f)), false);
    }

    // ------------------------------------------------------------------ 杂项

    /** 子类在 render 末尾调用：盖一层渐隐的黑色，实现从开屏画面过渡。 */
    protected void renderFadeIn(GuiGraphics g) {
        long dt = Util.getMillis() - openedAt;
        if (dt < FADE_MS) {
            float a = 1f - Ui.easeOut(dt / (float) FADE_MS);
            g.fill(0, 0, width, height, Ui.alpha(0xFF050505, a));
        }
    }

    protected boolean typing() {
        return getFocused() instanceof TextArea;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!typing() && RhodesTerminalClient.OPEN_TERMINAL.matches(keyCode, scanCode)) {
            minecraft.setScreen(null);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        // 不暂停：单人模式暂停时内置服务端不处理网络包
        return false;
    }
}
