package com.rhodesterminal.client.screen;

import com.rhodesterminal.account.TerminalAccount;
import com.rhodesterminal.client.ClientPayloadHandler;
import com.rhodesterminal.client.render.Avatars;
import com.rhodesterminal.client.render.Ui;
import com.rhodesterminal.network.RegisterAccountPayload;
import com.rhodesterminal.network.SyncAccountPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** 首次使用：输入代号、选择头像，提交到服务端注册。 */
public class RegisterScreen extends TerminalScreen implements ClientPayloadHandler.Listener {
    private static final int PANEL_W = 270, PANEL_H = 232;
    private static final int CELL = 44, AV_R = 15;

    private EditBox nameBox;
    private Button confirm;
    private String nameValue = "";
    private int selectedAvatar = 0;
    private boolean waiting;
    private Component error;

    private int px, py;

    public RegisterScreen() {
        super(Component.translatable("screen.rhodesterminal.register"));
    }

    @Override
    protected void init() {
        px = (width - PANEL_W) / 2;
        py = Math.max(6, (height - PANEL_H) / 2);

        nameBox = new EditBox(font, px + 20, py + 58, PANEL_W - 40, 18, Component.translatable("register.rhodesterminal.name"));
        nameBox.setMaxLength(TerminalAccount.NAME_MAX);
        nameBox.setValue(nameValue);
        nameBox.setHint(Component.translatable("register.rhodesterminal.name_hint"));
        nameBox.setResponder(v -> { nameValue = v; error = null; });
        addRenderableWidget(nameBox);
        setInitialFocus(nameBox);

        confirm = Button.builder(Component.translatable("register.rhodesterminal.confirm"), b -> submit())
                .bounds(px + PANEL_W / 2 - 60, py + PANEL_H - 30, 120, 20)
                .build();
        confirm.active = !waiting;
        addRenderableWidget(confirm);
    }

    private int avatarCenterX(int i) {
        return px + PANEL_W / 2 - 2 * CELL + CELL / 2 + (i % 4) * CELL;
    }

    private int avatarCenterY(int i) {
        return py + 112 + (i / 4) * CELL;
    }

    private void submit() {
        if (waiting) return;
        String name = nameValue.strip();
        if (!TerminalAccount.isValidName(name)) {
            error = Component.translatable("register.rhodesterminal.err_invalid", TerminalAccount.NAME_MIN, TerminalAccount.NAME_MAX);
            return;
        }
        waiting = true;
        confirm.active = false;
        error = null;
        PacketDistributor.sendToServer(new RegisterAccountPayload(name, selectedAvatar));
    }

    @Override
    public void onAccountSync(SyncAccountPayload p) {
        waiting = false;
        if (confirm != null) confirm.active = true;
        switch (p.status()) {
            case SyncAccountPayload.STATUS_REGISTERED -> {
                if (p.hasAccount()) minecraft.setScreen(new FeedScreen());
            }
            case SyncAccountPayload.STATUS_NAME_TAKEN -> error = Component.translatable("register.rhodesterminal.err_taken");
            case SyncAccountPayload.STATUS_INVALID -> error = Component.translatable("register.rhodesterminal.err_invalid", TerminalAccount.NAME_MIN, TerminalAccount.NAME_MAX);
            default -> {}
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int lift = 0;
        // 阴影 + 面板 + 黑色页眉
        Ui.roundRect(g, px + 3, py + 4 + lift, PANEL_W, PANEL_H, 4, 0x33000000);
        Ui.roundRect(g, px, py + lift, PANEL_W, PANEL_H, 4, 0xF2F6F6F6);
        Ui.roundRect(g, px, py + lift, PANEL_W, 30, 4, 0xFF161616);
        g.fill(px, py + 26 + lift, px + PANEL_W, py + 30 + lift, 0xFF161616);
        g.fill(px, py + 30 + lift, px + PANEL_W, py + 31 + lift, 0xFFE0B341); // 一条细的强调色
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);

        g.drawString(font, Component.translatable("register.rhodesterminal.title"), px + 12, py + 7, 0xFFFFFFFF, false);
        g.drawString(font, "NEW OPERATOR PROFILE", px + 12, py + 18, 0xFF8A8A8A, false);

        g.drawString(font, Component.translatable("register.rhodesterminal.name"), px + 20, py + 46, 0xFF333333, false);
        g.drawString(font, Component.translatable("register.rhodesterminal.avatar"), px + 20, py + 84, 0xFF333333, false);

        for (int i = 0; i < Avatars.COUNT; i++) {
            int cx = avatarCenterX(i), cy = avatarCenterY(i);
            boolean hover = Math.hypot(mouseX - cx, mouseY - cy) <= AV_R + 2;
            int ring = i == selectedAvatar ? 0xFF161616 : hover ? 0xFF9A9A9A : 0;
            Avatars.draw(g, cx, cy, AV_R, i, ring);
        }
        Component avName = Avatars.name(selectedAvatar);
        g.drawCenteredString(font, avName, px + PANEL_W / 2, py + 112 + CELL + AV_R + 8, 0xFF555555);

        if (error != null) {
            g.drawCenteredString(font, error, px + PANEL_W / 2, py + PANEL_H - 44, 0xFFD23B3B);
        } else if (waiting) {
            g.drawCenteredString(font, Component.translatable("register.rhodesterminal.waiting"), px + PANEL_W / 2, py + PANEL_H - 44, 0xFF777777);
        }

        renderFadeIn(g);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int i = 0; i < Avatars.COUNT; i++) {
                if (Math.hypot(mouseX - avatarCenterX(i), mouseY - avatarCenterY(i)) <= AV_R + 2) {
                    selectedAvatar = i;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
