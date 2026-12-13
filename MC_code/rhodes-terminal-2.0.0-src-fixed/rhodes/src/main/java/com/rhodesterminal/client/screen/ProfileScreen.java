package com.rhodesterminal.client.screen;

import com.rhodesterminal.client.ClientState;
import com.rhodesterminal.client.image.LocalImages;
import com.rhodesterminal.client.image.RemoteImages;
import com.rhodesterminal.client.image.Uploader;
import com.rhodesterminal.client.render.Avatars;
import com.rhodesterminal.client.render.Fonts;
import com.rhodesterminal.client.render.Ui;
import com.rhodesterminal.client.widget.TButton;
import com.rhodesterminal.client.widget.TextArea;
import com.rhodesterminal.common.Limits;
import com.rhodesterminal.network.Packets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Path;
import java.util.List;

/** 注册 / 编辑档案：代号（随时可改）和头像（本地图片或默认）。 */
public class ProfileScreen extends TerminalScreen {
    private final boolean register;
    private TextArea nameBox;
    private TButton pick, reset, confirm;
    private int px, py, pw, ph;

    private String nameValue;
    /** 当前选择的头像哈希（"" = 默认）。 */
    private String avatar;
    /** 本地选的新头像，保存时才上传。 */
    private byte[] pendingBytes;
    private boolean preparing, saving;
    private Component error;

    public ProfileScreen(boolean register) {
        super(Component.translatable(register ? "screen.rhodesterminal.register" : "screen.rhodesterminal.profile"));
        this.register = register;
        this.nameValue = ClientState.name();
        this.avatar = ClientState.avatar();
    }

    @Override
    protected void init() {
        pw = Math.min(270, width - 40);
        ph = 236;
        px = (width - pw) / 2;
        py = Math.max(46, (height - ph) / 2 + 6);

        int by = py + 100;
        pick = new TButton(px + pw / 2 - 104, by, 100, 18, Component.translatable("profile.rhodesterminal.pick"), TButton.Kind.GHOST, this::pickAvatar);
        reset = new TButton(px + pw / 2 + 4, by, 100, 18, Component.translatable("profile.rhodesterminal.default"), TButton.Kind.GHOST, () -> {
            avatar = "";
            pendingBytes = null;
            error = null;
        });
        addRenderableWidget(pick);
        addRenderableWidget(reset);

        nameBox = new TextArea(px + 20, py + 142, pw - 40, 22, Limits.NAME_MAX, false)
                .placeholder(Component.translatable("profile.rhodesterminal.name_hint"))
                .onChange(v -> { nameValue = v; error = null; })
                .onSubmit(this::save);
        nameBox.setValue(nameValue);
        addRenderableWidget(nameBox);
        setInitialFocus(nameBox);

        confirm = new TButton(px + pw / 2 - 60, py + ph - 32, 120, 22,
                Component.translatable(register ? "profile.rhodesterminal.register" : "profile.rhodesterminal.save"), TButton.Kind.PRIMARY, this::save);
        addRenderableWidget(confirm);
    }

    private void pickAvatar() {
        LocalImages.pick(Component.translatable("profile.rhodesterminal.pick_title").getString(), false, files -> {
            if (!files.isEmpty()) loadAvatar(files.get(0));
        });
    }

    private void loadAvatar(Path file) {
        preparing = true;
        error = null;
        LocalImages.prepare(file, true, Math.min(ClientState.maxImageBytes, 1024 * 1024)).whenCompleteAsync((res, err) -> {
            preparing = false;
            if (err != null || res == null) {
                error = Component.translatable("compose.rhodesterminal.bad_image", file.getFileName().toString());
                return;
            }
            pendingBytes = res.bytes();
            avatar = res.hash();
            RemoteImages.putLocal(res.hash(), res.bytes());
        }, minecraft);
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        paths.stream().filter(LocalImages::looksLikeImage).findFirst().ifPresent(this::loadAvatar);
    }

    private void save() {
        if (saving || preparing) return;
        String name = nameValue.strip();
        if (!Limits.isValidName(name)) {
            error = Component.translatable("profile.rhodesterminal.err_invalid", Limits.NAME_MIN, Limits.NAME_MAX);
            return;
        }
        saving = true;
        error = null;
        if (pendingBytes != null) {
            byte[] bytes = pendingBytes;
            Uploader.upload(bytes, r -> {
                if (!r.ok()) {
                    saving = false;
                    error = Component.translatable("upload.rhodesterminal." + r.error());
                    return;
                }
                pendingBytes = null;
                avatar = r.hash();
                PacketDistributor.sendToServer(new Packets.SetProfile(name, avatar));
            });
        } else {
            PacketDistributor.sendToServer(new Packets.SetProfile(name, avatar));
        }
    }

    @Override
    public void onProfileSync(Packets.Profile p) {
        if (!saving) return;
        saving = false;
        switch (p.status()) {
            case Packets.Profile.SAVED -> {
                FeedScreen feed = new FeedScreen(!register);
                minecraft.setScreen(feed);
                if (!register) feed.toast(Component.translatable("profile.rhodesterminal.saved"), true);
            }
            case Packets.Profile.NAME_TAKEN -> error = Component.translatable("profile.rhodesterminal.err_taken");
            case Packets.Profile.INVALID -> error = Component.translatable("profile.rhodesterminal.err_invalid", Limits.NAME_MIN, Limits.NAME_MAX);
            case Packets.Profile.AVATAR_MISSING -> error = Component.translatable("profile.rhodesterminal.err_avatar");
            default -> {}
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        Ui.shadow(g, px, py, pw, ph, 10, 1.4f);
        Ui.roundRect(g, px, py, pw, ph, 10, Ui.CARD);
        // 顶部青色条，和纯文字动态卡片一样
        Ui.roundTop(g, px, py, pw, 46, 10, Ui.TEAL);
        Ui.logo(g, px + pw - 30, py + 26, 34, 0x55FFFFFF);
        g.drawString(font, Fonts.monoSmall("Operator Profile."), px + 14, py + 7, 0xCCFFFFFF, false);
        g.drawString(font, Fonts.trBold(register ? "profile.rhodesterminal.title_register" : "profile.rhodesterminal.title_edit"), px + 14, py + 20, 0xFFFFFFFF, false);
        Ui.vGradient(g, px, py + 34, pw, 12, 0x00FFFFFF, 0xFFFFFFFF);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        boolean busy = saving || preparing;
        if (confirm != null) confirm.active = !busy;
        if (pick != null) pick.active = !busy && !LocalImages.dialogOpen();
        if (reset != null) reset.active = !busy && !avatar.isEmpty();
        super.render(g, mx, my, pt);

        float cx = px + pw / 2f, cy = py + 70;
        Avatars.draw(g, cx, cy, 24, avatar, 0xFFFFFFFF);
        if (preparing) g.drawCenteredString(font, Fonts.tr("profile.rhodesterminal.processing"), (int) cx, (int) cy + 28, Ui.GRAY);

        g.drawString(font, Fonts.trBold("profile.rhodesterminal.name"), px + 20, py + 130, Ui.INK, false);
        Component hint = Fonts.tr("profile.rhodesterminal.rule", Limits.NAME_MIN, Limits.NAME_MAX);
        g.drawString(font, hint, px + 20, py + 168, Ui.LIGHT, false);
        g.drawString(font, Fonts.tr("profile.rhodesterminal.drop_hint"), px + 20, py + 180, Ui.LIGHT, false);

        if (error != null) {
            Component e = Fonts.sans(error);
            g.drawString(font, e, px + (pw - font.width(e)) / 2, py + ph - 46, Ui.RED, false);
        } else if (saving) {
            Component w = Fonts.tr("profile.rhodesterminal.saving");
            g.drawString(font, w, px + (pw - font.width(w)) / 2, py + ph - 46, Ui.GRAY, false);
        }

        renderHeader(g, mx, my);
        renderToast(g);
        renderFadeIn(g);
    }

    @Override
    protected void onBack() {
        if (register) minecraft.setScreen(null);
        else minecraft.setScreen(new FeedScreen(true));
    }

    @Override
    public void onClose() {
        onBack();
    }
}
