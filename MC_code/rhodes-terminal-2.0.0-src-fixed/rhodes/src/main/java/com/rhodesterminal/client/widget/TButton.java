package com.rhodesterminal.client.widget;

import com.rhodesterminal.client.render.Fonts;
import com.rhodesterminal.client.render.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** 胶囊形按钮：PRIMARY 青底白字，GHOST 白底黑字，DANGER 白底红字。 */
public class TButton extends AbstractButton {
    public enum Kind { PRIMARY, GHOST, DANGER }

    private final Kind kind;
    private final Runnable action;

    public TButton(int x, int y, int w, int h, Component label, Kind kind, Runnable action) {
        super(x, y, w, h, Fonts.bold(label));
        this.kind = kind;
        this.action = action;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean hover = active && isHoveredOrFocused();
        int bg, fg;
        switch (kind) {
            case PRIMARY -> { bg = active ? (hover ? Ui.TEAL_DARK : Ui.TEAL) : 0xFFB5DCDD; fg = 0xFFFFFFFF; }
            case DANGER -> { bg = hover ? 0xFFFFECEC : 0xFFFFFFFF; fg = active ? Ui.RED : Ui.LIGHT; }
            default -> { bg = hover ? 0xFFF0F2F3 : 0xFFFFFFFF; fg = active ? Ui.INK : Ui.LIGHT; }
        }
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        if (kind != Kind.PRIMARY) Ui.roundRect(g, x, y, w, h, h / 2, 0x22000000);
        Ui.roundRect(g, x + (kind != Kind.PRIMARY ? 1 : 0), y + (kind != Kind.PRIMARY ? 1 : 0),
                w - (kind != Kind.PRIMARY ? 2 : 0), h - (kind != Kind.PRIMARY ? 2 : 0), h / 2, bg);
        Font font = Minecraft.getInstance().font;
        int tw = font.width(getMessage());
        g.drawString(font, getMessage(), x + (w - tw) / 2, y + (h - 8) / 2, fg, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
