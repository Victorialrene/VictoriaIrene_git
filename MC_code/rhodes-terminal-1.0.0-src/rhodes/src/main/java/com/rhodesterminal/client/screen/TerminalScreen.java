package com.rhodesterminal.client.screen;

import com.rhodesterminal.client.RhodesTerminalClient;
import com.rhodesterminal.client.render.FlowGrid;
import com.rhodesterminal.client.render.Ui;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** 注册页和主界面的公共父类：流动网格背景、从黑屏淡入、再按一次快捷键关闭。 */
public abstract class TerminalScreen extends Screen {
    private static final long FADE_MS = 450;
    protected final long openedAt = Util.getMillis();

    protected TerminalScreen(Component title) {
        super(title);
    }

    protected float sinceOpen() {
        return (Util.getMillis() - openedAt) / 1000f;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        FlowGrid.render(g, width, height, FlowGrid.time());
        // 角落的装饰文字
        int c = 0x66000000;
        g.drawString(font, "RHODES ISLAND // PRTS NET", 6, height - 12, c, false);
        String right = String.format("NODE %04X  //  %s", (int) (FlowGrid.time() * 7) & 0xFFFF, "ONLINE");
        g.drawString(font, right, width - 6 - font.width(right), height - 12, c, false);
    }

    /** 子类在 render 末尾调用：盖一层渐隐的黑色，实现从开屏画面过渡。 */
    protected void renderFadeIn(GuiGraphics g) {
        long dt = Util.getMillis() - openedAt;
        if (dt < FADE_MS) {
            float a = 1f - Ui.easeOut(dt / (float) FADE_MS);
            g.fill(0, 0, width, height, Ui.alpha(0xFF050505, a));
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean typing = getFocused() instanceof EditBox;
        if (!typing && RhodesTerminalClient.OPEN_TERMINAL.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        // 不暂停：单人模式暂停时内置服务端不处理我们的网络包
        return false;
    }
}
