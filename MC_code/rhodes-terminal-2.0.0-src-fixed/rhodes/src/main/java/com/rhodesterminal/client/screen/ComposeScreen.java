package com.rhodesterminal.client.screen;

import com.rhodesterminal.client.ClientState;
import com.rhodesterminal.client.image.LocalImages;
import com.rhodesterminal.client.image.RemoteImages;
import com.rhodesterminal.client.image.Uploader;
import com.rhodesterminal.client.render.Fonts;
import com.rhodesterminal.client.render.Ui;
import com.rhodesterminal.client.widget.TButton;
import com.rhodesterminal.client.widget.TextArea;
import com.rhodesterminal.network.Packets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** 发动态：正文 + 最多 N 张本地图片（文件选择框或直接拖进游戏窗口）。草稿在关闭后保留。 */
public class ComposeScreen extends TerminalScreen {
    private static final int TILE = 46;

    private static final class Attachment {
        final Path source;
        String hash;
        byte[] bytes;
        boolean failed;
        String error = "";
        Attachment(Path source) { this.source = source; }
        boolean ready() { return hash != null; }
    }

    // 草稿（关闭界面不丢）
    private static String draftText = "";
    private static final List<Attachment> draftImages = new ArrayList<>();

    private TextArea text;
    private TButton publish, cancel;
    private int px, py, pw, ph;

    private boolean publishing;
    private int uploadIndex;
    private int currentUpload = -1;
    private final List<String> uploadedHashes = new ArrayList<>();
    private Component status;
    private boolean statusError;

    public ComposeScreen() {
        super(Component.translatable("screen.rhodesterminal.compose"));
    }

    @Override
    protected void init() {
        pw = Math.min(330, width - 40);
        ph = 250;
        px = (width - pw) / 2;
        // 窗口太矮时把面板往上提，保证底部的「发布 / 取消」按钮不会被裁到屏幕外
        py = Math.min(Math.max(46, (height - ph) / 2 + 6), Math.max(6, height - ph - 6));
        text = new TextArea(px + 14, py + 36, pw - 28, 92, ClientState.maxPostChars, true)
                .placeholder(Component.translatable("compose.rhodesterminal.hint"))
                .onChange(v -> draftText = v)
                .onSubmit(this::startPublish);
        text.setValue(draftText);
        addRenderableWidget(text);
        setInitialFocus(text);

        cancel = new TButton(px + pw - 14 - 64 - 8 - 64, py + ph - 30, 64, 20, Component.translatable("compose.rhodesterminal.cancel"), TButton.Kind.GHOST, this::onBack);
        publish = new TButton(px + pw - 14 - 64, py + ph - 30, 64, 20, Component.translatable("compose.rhodesterminal.publish"), TButton.Kind.PRIMARY, this::startPublish);
        addRenderableWidget(cancel);
        addRenderableWidget(publish);
        updateButtons();
    }

    private void updateButtons() {
        if (publish == null) return;
        boolean preparing = draftImages.stream().anyMatch(a -> !a.ready() && !a.failed);
        boolean hasContent = !draftText.isBlank() || draftImages.stream().anyMatch(Attachment::ready);
        publish.active = !publishing && !preparing && hasContent && ClientState.hasProfile();
        cancel.active = !publishing;
        text.active = !publishing;
    }

    // ------------------------------------------------------------------ 图片

    private int tilesY() { return py + 36 + 92 + 22; }

    private void addFiles(List<Path> files) {
        for (Path f : files) {
            if (draftImages.size() >= ClientState.maxImages) {
                setStatus(Component.translatable("compose.rhodesterminal.max_images", ClientState.maxImages), true);
                break;
            }
            Attachment a = new Attachment(f);
            draftImages.add(a);
            LocalImages.prepare(f, false, ClientState.maxImageBytes).whenCompleteAsync((res, err) -> {
                if (err != null || res == null) {
                    a.failed = true;
                    a.error = err == null ? "?" : err.toString();
                    setStatus(Component.translatable("compose.rhodesterminal.bad_image", f.getFileName().toString()), true);
                } else {
                    a.bytes = res.bytes();
                    a.hash = res.hash();
                    RemoteImages.putLocal(res.hash(), res.bytes());
                }
                updateButtons();
            }, minecraft);
        }
        updateButtons();
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (publishing) return;
        List<Path> imgs = paths.stream().filter(LocalImages::looksLikeImage).toList();
        if (imgs.isEmpty()) setStatus(Component.translatable("compose.rhodesterminal.drop_not_image"), true);
        else addFiles(imgs);
    }

    private void setStatus(Component c, boolean error) {
        status = c;
        statusError = error;
    }

    // ------------------------------------------------------------------ 发布

    private void startPublish() {
        if (publishing) return;
        draftImages.removeIf(a -> a.failed);
        if (draftText.isBlank() && draftImages.isEmpty()) return;
        publishing = true;
        uploadIndex = 0;
        uploadedHashes.clear();
        updateButtons();
        uploadNext();
    }

    private void uploadNext() {
        if (uploadIndex >= draftImages.size()) {
            setStatus(Component.translatable("compose.rhodesterminal.sending"), false);
            PacketDistributor.sendToServer(new Packets.CreatePost(draftText, List.copyOf(uploadedHashes)));
            return;
        }
        Attachment a = draftImages.get(uploadIndex);
        setStatus(Component.translatable("compose.rhodesterminal.uploading", uploadIndex + 1, draftImages.size()), false);
        currentUpload = Uploader.upload(a.bytes, r -> {
            currentUpload = -1;
            if (!publishing) return;
            if (!r.ok()) {
                publishing = false;
                setStatus(Component.translatable("upload.rhodesterminal." + r.error()), true);
                updateButtons();
                return;
            }
            uploadedHashes.add(r.hash());
            uploadIndex++;
            uploadNext();
        });
    }

    @Override
    public void onNotice(String key, boolean ok) {
        if (publishing && "posted".equals(key)) {
            draftText = "";
            draftImages.clear();
            FeedScreen feed = new FeedScreen(true);
            minecraft.setScreen(feed);
            feed.toast(Component.translatable("notice.rhodesterminal.posted"), true);
            return;
        }
        if (publishing) {
            publishing = false;
            setStatus(Component.translatable("notice.rhodesterminal." + key), !ok);
            updateButtons();
            return;
        }
        super.onNotice(key, ok);
    }

    // ------------------------------------------------------------------ 绘制

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        Ui.shadow(g, px, py, pw, ph, 10, 1.4f);
        Ui.roundRect(g, px, py, pw, ph, 10, Ui.CARD);
        g.drawString(font, Fonts.monoSmall("Post."), px + 14, py + 6, 0xFF7D8186, false);
        g.drawString(font, Fonts.trBold("compose.rhodesterminal.title"), px + 14, py + 18, Ui.INK, false);
        Component count = Fonts.sans(text == null ? "0" : text.length() + " / " + ClientState.maxPostChars);
        g.drawString(font, count, px + pw - 14 - font.width(count), py + 18, Ui.LIGHT, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        updateButtons();

        int y = tilesY();
        g.drawString(font, Fonts.tr("compose.rhodesterminal.images", draftImages.size(), ClientState.maxImages), px + 14, y - 12, Ui.GRAY, false);
        int x = px + 14;
        for (int i = 0; i < draftImages.size(); i++) {
            Attachment a = draftImages.get(i);
            Ui.roundRect(g, x, y, TILE, TILE, 6, 0xFFE7EAEC);
            RemoteImages.Img img = a.ready() ? RemoteImages.peek(a.hash) : null;
            if (img != null && img.ready()) {
                Ui.imageCover(g, img.tex, img.width, img.height, x, y, TILE, TILE, 1f);
            } else {
                Ui.logo(g, x + TILE / 2f, y + TILE / 2f, 18, a.failed ? 0xFFE0A0A0 : 0xFFC0C5C9);
            }
            if (publishing && i == uploadIndex && currentUpload >= 0) {
                float prog = Uploader.progress(currentUpload);
                g.fill(x, y + TILE - 3, x + Math.round(TILE * prog), y + TILE, Ui.TEAL);
            }
            if (!publishing && Ui.in(mx, my, x, y, TILE, TILE)) {
                Ui.disc(g, x + TILE - 6, y + 6, 6, 0xDD000000);
                Ui.cross(g, x + TILE - 6, y + 6, 2, 0xFFFFFFFF);
            }
            x += TILE + 6;
        }
        if (draftImages.size() < ClientState.maxImages && !publishing) {
            boolean hover = Ui.in(mx, my, x, y, TILE, TILE) && !LocalImages.dialogOpen();
            Ui.roundRect(g, x, y, TILE, TILE, 6, hover ? Ui.TEAL_SOFT : 0xFFF1F3F4);
            Ui.plus(g, x + TILE / 2, y + TILE / 2, 7, 2, hover ? Ui.TEAL_DARK : 0xFF9A9EA2);
        }
        g.drawString(font, Fonts.tr("compose.rhodesterminal.drop_hint"), px + 14, y + TILE + 6, Ui.LIGHT, false);

        if (status != null) {
            g.drawString(font, Fonts.ellipsize(font, Fonts.sans(status), pw - 180), px + 14, py + ph - 24, statusError ? Ui.RED : Ui.TEAL_DARK, false);
        } else if (!ClientState.hasProfile()) {
            g.drawString(font, Fonts.tr("notice.rhodesterminal.no_profile"), px + 14, py + ph - 24, Ui.RED, false);
        }

        renderHeader(g, mx, my);
        renderToast(g);
        renderFadeIn(g);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && !publishing) {
            int y = tilesY(), x = px + 14;
            for (int i = 0; i < draftImages.size(); i++) {
                if (Ui.in(mx, my, x, y, TILE, TILE)) {
                    draftImages.remove(i);
                    status = null;
                    updateButtons();
                    return true;
                }
                x += TILE + 6;
            }
            if (draftImages.size() < ClientState.maxImages && Ui.in(mx, my, x, y, TILE, TILE)) {
                LocalImages.pick(Component.translatable("compose.rhodesterminal.pick_title").getString(), true, this::addFiles);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    protected void onBack() {
        if (publishing) return;
        minecraft.setScreen(new FeedScreen(true));
    }

    @Override
    public void onClose() {
        onBack();
    }
}
