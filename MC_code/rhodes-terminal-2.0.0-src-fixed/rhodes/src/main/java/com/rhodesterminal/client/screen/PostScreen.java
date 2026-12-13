package com.rhodesterminal.client.screen;

import com.rhodesterminal.client.ClientState;
import com.rhodesterminal.client.image.RemoteImages;
import com.rhodesterminal.client.render.Avatars;
import com.rhodesterminal.client.render.Fonts;
import com.rhodesterminal.client.render.Ui;
import com.rhodesterminal.client.widget.TButton;
import com.rhodesterminal.client.widget.TextArea;
import com.rhodesterminal.network.Packets;
import com.rhodesterminal.network.Views.CommentView;
import com.rhodesterminal.network.Views.PostView;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** 动态详情：全文、全部图片（点击放大）、点赞、评论列表和评论输入框。 */
public class PostScreen extends TerminalScreen {
    private static final int TOP = 48, PAD = 14, BAR_H = 30;

    private final String postId;
    private TextArea input;
    private TButton send;

    private double scroll, scrollTarget;
    private int contentH;
    private boolean scrollToBottom;
    private long deleteArmedAt = -1;
    private int viewer = -1; // 正在放大查看的图片下标

    // 本帧的点击区域
    private final List<int[]> imageHits = new ArrayList<>();          // x,y,w,h,index
    private final List<Object[]> commentDeleteHits = new ArrayList<>(); // int[]{x,y,w,h}, commentId
    private int[] likeHit, deleteHit;

    public PostScreen(String postId) {
        super(Component.translatable("screen.rhodesterminal.post"));
        this.postId = postId;
        ClientState.beginDetail(postId);
        PacketDistributor.sendToServer(new Packets.OpenPost(postId));
    }

    private int colW() { return Math.min(360, width - 40); }
    private int colX() { return (width - colW()) / 2; }
    private int panelBottom() { return height - BAR_H - 16; }

    @Override
    protected void init() {
        String keep = input == null ? "" : input.getValue();
        int w = colW(), x = colX(), y = height - BAR_H - 6;
        input = new TextArea(x + 5, y + 4, w - 66, BAR_H - 8, ClientState.maxCommentChars, false)
                .placeholder(Component.translatable("post.rhodesterminal.comment_hint"))
                .onSubmit(this::submit);
        input.setValue(keep);
        addRenderableWidget(input);
        send = new TButton(x + w - 58, y + 4, 54, BAR_H - 8, Component.translatable("post.rhodesterminal.send"), TButton.Kind.PRIMARY, this::submit);
        addRenderableWidget(send);
    }

    private void submit() {
        String text = input.getValue().strip();
        if (text.isEmpty()) return;
        PacketDistributor.sendToServer(new Packets.AddComment(postId, text));
        input.setValue("");
        scrollToBottom = true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        int w = colW(), x = colX(), y = height - BAR_H - 6;
        // 底部输入栏
        Ui.shadow(g, x, y, w, BAR_H, BAR_H / 2, 1f);
        Ui.roundRect(g, x, y, w, BAR_H, BAR_H / 2, Ui.CARD);
        drawContent(g, mx, my);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt); // 背景（含正文）+ 输入框
        renderHeader(g, mx, my);
        if (viewer >= 0) drawViewer(g, mx, my);
        renderToast(g);
        renderFadeIn(g);
    }

    private void drawContent(GuiGraphics g, int mx, int my) {
        scroll += (scrollTarget - scroll) * 0.35;
        int w = colW(), x = colX(), top = TOP, bottom = panelBottom();
        imageHits.clear();
        commentDeleteHits.clear();
        likeHit = deleteHit = null;

        PostView p = ClientState.detailPost();
        if (!ClientState.detailExists() || p == null) {
            Component msg = Fonts.tr(ClientState.detailExists() ? "post.rhodesterminal.loading" : "post.rhodesterminal.deleted");
            Ui.roundRect(g, x, top, w, 50, 10, Ui.CARD);
            g.drawString(font, msg, x + (w - font.width(msg)) / 2, top + 21, Ui.GRAY, false);
            return;
        }

        int panelH = Math.min(bottom - top, contentH + PAD);
        Ui.shadow(g, x, top, w, Math.max(panelH, 40), 10, 1f);
        Ui.roundRect(g, x, top, w, Math.max(panelH, 40), 10, Ui.CARD);
        g.enableScissor(x, top + 2, x + w, bottom);

        int iw = w - PAD * 2;
        int y0 = top + PAD - (int) Math.round(scroll);
        int y = y0;

        // ---- 作者
        Avatars.draw(g, x + PAD + 13, y + 13, 13, p.authorAvatar());
        g.drawString(font, Fonts.ellipsize(font, Fonts.bold(p.authorName()), iw - 80), x + PAD + 33, y + 3, Ui.INK, false);
        Component sub = p.location().isEmpty() ? Fonts.timeAgo(p.createdAt())
                : Fonts.timeAgo(p.createdAt()).append(Fonts.sans("  \u00b7  ")).append(Fonts.mono(p.location()));
        g.drawString(font, Fonts.ellipsize(font, sub, iw - 40), x + PAD + 33, y + 15, Ui.GRAY, false);
        if (p.canDelete()) {
            boolean armed = deleteArmedAt > 0 && Util.getMillis() - deleteArmedAt < 3000;
            Component del = Fonts.trBold(armed ? "post.rhodesterminal.delete_confirm" : "post.rhodesterminal.delete");
            int dw = font.width(del) + 14, dx = x + w - PAD - dw;
            boolean hover = Ui.in(mx, my, dx, y + 4, dw, 16);
            Ui.roundRect(g, dx, y + 4, dw, 16, 8, armed ? Ui.RED : hover ? 0xFFFFECEC : 0xFFF6F6F6);
            g.drawString(font, del, dx + 7, y + 8, armed ? 0xFFFFFFFF : Ui.RED, false);
            deleteHit = new int[]{dx, y + 4, dw, 16};
        }
        y += 34;

        // ---- 正文
        if (!p.text().isEmpty()) {
            for (FormattedCharSequence line : Fonts.wrap(font, Fonts.sans(p.text()), iw, 0)) {
                g.drawString(font, line, x + PAD, y, Ui.TEXT, false);
                y += 11;
            }
            y += 6;
        }

        // ---- 图片
        for (int i = 0; i < p.images().size(); i++) {
            RemoteImages.Img img = RemoteImages.get(p.images().get(i));
            int ih = Math.round(iw * (img != null && img.ready() ? Mth.clamp(img.aspect(), 0.3f, 1.6f) : 0.6f));
            if (y + ih > top && y < bottom) {
                if (img != null && img.ready()) {
                    Ui.imageCover(g, img.tex, img.width, img.height, x + PAD, y, iw, ih, 1f);
                } else {
                    g.fill(x + PAD, y, x + PAD + iw, y + ih, 0xFFE7EAEC);
                    Ui.logo(g, x + PAD + iw / 2f, y + ih / 2f, 30, img != null && img.failed() ? 0xFFE0A0A0 : 0xFFC9CED2);
                }
            }
            imageHits.add(new int[]{x + PAD, y, iw, ih, i});
            y += ih + 6;
        }

        // ---- 点赞 / 评论数
        y += 2;
        boolean likeHover = Ui.in(mx, my, x + PAD, y, 60, 18);
        if (p.liked()) {
            Ui.disc(g, x + PAD + 8, y + 8, 8.5f, Ui.TEAL);
            Ui.logo(g, x + PAD + 8, y + 8, 11, 0xFFFFFFFF);
        } else {
            Ui.disc(g, x + PAD + 8, y + 8, 8.5f, likeHover ? Ui.TEAL : 0xFFB0B4B8);
            Ui.disc(g, x + PAD + 8, y + 8, 7.5f, 0xFFFFFFFF);
            Ui.logo(g, x + PAD + 8, y + 8, 11, likeHover ? Ui.TEAL : 0xFF9A9EA2);
        }
        Component likeText = p.likes() == 0 ? Fonts.trBold("feed.rhodesterminal.like") : Fonts.trBold("post.rhodesterminal.likes", p.likes());
        g.drawString(font, likeText, x + PAD + 21, y + 4, p.liked() ? Ui.TEAL_DARK : 0xFF55595D, false);
        likeHit = new int[]{x + PAD - 2, y - 2, font.width(likeText) + 26, 20};
        y += 24;

        // ---- 评论
        g.fill(x + PAD, y, x + w - PAD, y + 1, 0xFFE6E8EA);
        y += 8;
        List<CommentView> cs = ClientState.detailComments();
        g.drawString(font, Fonts.trBold("post.rhodesterminal.comments", cs.size()), x + PAD, y, Ui.INK, false);
        g.drawString(font, Fonts.monoSmall("Comments."), x + w - PAD - font.width(Fonts.monoSmall("Comments.")), y + 1, Ui.LIGHT, false);
        y += 16;
        if (cs.isEmpty()) {
            g.drawString(font, Fonts.tr("post.rhodesterminal.no_comments"), x + PAD, y, Ui.LIGHT, false);
            y += 14;
        }
        for (CommentView c : cs) {
            List<FormattedCharSequence> lines = Fonts.wrap(font, Fonts.sans(c.text()), iw - 24, 0);
            int ch = 13 + lines.size() * 11 + 6;
            if (y + ch > top && y < bottom) {
                boolean hover = Ui.in(mx, my, x + PAD, y - 2, iw, ch);
                if (hover) Ui.roundRect(g, x + PAD - 4, y - 3, iw + 8, ch, 6, 0xFFF5F7F8);
                Avatars.draw(g, x + PAD + 8, y + 7, 8, c.authorAvatar());
                g.drawString(font, Fonts.ellipsize(font, Fonts.bold(c.authorName()), iw - 110), x + PAD + 22, y + 2, Ui.TEAL_DARK, false);
                Component t = Fonts.timeAgo(c.createdAt());
                int tx = x + w - PAD - font.width(t);
                if (c.canDelete() && hover) {
                    tx -= 14;
                    boolean dh = Ui.in(mx, my, x + w - PAD - 10, y, 12, 12);
                    Ui.cross(g, x + w - PAD - 4, y + 6, 3, dh ? Ui.RED : Ui.GRAY);
                    commentDeleteHits.add(new Object[]{new int[]{x + w - PAD - 11, y - 1, 14, 14}, c.id()});
                }
                g.drawString(font, t, tx, y + 2, Ui.LIGHT, false);
                int ly = y + 14;
                for (FormattedCharSequence l : lines) {
                    g.drawString(font, l, x + PAD + 22, ly, Ui.TEXT, false);
                    ly += 11;
                }
            }
            y += ch;
        }
        g.disableScissor();

        contentH = y - y0 + PAD;
        double max = Math.max(0, contentH + PAD - (bottom - top));
        if (scrollToBottom && cs.size() > 0) { scrollTarget = max; }
        scrollTarget = Mth.clamp(scrollTarget, 0, max);
    }

    private void drawViewer(GuiGraphics g, int mx, int my) {
        PostView p = ClientState.detailPost();
        if (p == null || viewer >= p.images().size()) { viewer = -1; return; }
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.fill(0, 0, width, height, 0xE6101112);
        RemoteImages.Img img = RemoteImages.get(p.images().get(viewer));
        if (img != null && img.ready()) {
            float s = Math.min(width * 0.9f / img.width, (height - 50) * 0.92f / img.height);
            float w = img.width * s, h = img.height * s;
            Ui.image(g, img.tex, (width - w) / 2, (height - h) / 2, w, h, 0, 0, img.width, img.height, img.width, img.height, 1f);
        } else {
            Ui.logo(g, width / 2f, height / 2f, 40, 0xFF5A5E62);
        }
        if (p.images().size() > 1) {
            Component n = Fonts.mono((viewer + 1) + " / " + p.images().size());
            g.drawString(font, n, (width - font.width(n)) / 2, height - 18, 0xFFDDDDDD, false);
            g.drawString(font, Fonts.bold("\u2039"), 14, height / 2 - 4, 0xFFFFFFFF, false);
            g.drawString(font, Fonts.bold("\u203a"), width - 20, height / 2 - 4, 0xFFFFFFFF, false);
        }
        g.drawString(font, Fonts.tr("post.rhodesterminal.viewer_hint"), 10, 10, 0xFF9A9EA2, false);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ 交互

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (viewer >= 0) {
            PostView p = ClientState.detailPost();
            int n = p == null ? 0 : p.images().size();
            if (n > 1 && mx < width * 0.2) viewer = (viewer + n - 1) % n;
            else if (n > 1 && mx > width * 0.8) viewer = (viewer + 1) % n;
            else viewer = -1;
            return true;
        }
        if (button == 0 && my >= TOP && my < panelBottom()) {
            PostView p = ClientState.detailPost();
            if (deleteHit != null && Ui.in(mx, my, deleteHit[0], deleteHit[1], deleteHit[2], deleteHit[3]) && p != null) {
                if (deleteArmedAt > 0 && Util.getMillis() - deleteArmedAt < 3000) {
                    PacketDistributor.sendToServer(new Packets.DeletePost(postId));
                    deleteArmedAt = -1;
                } else {
                    deleteArmedAt = Util.getMillis();
                }
                return true;
            }
            if (likeHit != null && Ui.in(mx, my, likeHit[0], likeHit[1], likeHit[2], likeHit[3]) && p != null) {
                ClientState.localToggleLike(postId);
                PacketDistributor.sendToServer(new Packets.ToggleLike(postId));
                return true;
            }
            for (Object[] h : commentDeleteHits) {
                int[] r = (int[]) h[0];
                if (Ui.in(mx, my, r[0], r[1], r[2], r[3])) {
                    PacketDistributor.sendToServer(new Packets.DeleteComment(postId, (String) h[1]));
                    return true;
                }
            }
            for (int[] r : imageHits) {
                if (Ui.in(mx, my, r[0], r[1], r[2], r[3])) { viewer = r[4]; return true; }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (viewer >= 0) return true;
        scrollToBottom = false;
        scrollTarget -= sy * 30;
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (viewer >= 0) {
            PostView p = ClientState.detailPost();
            int n = p == null ? 1 : Math.max(1, p.images().size());
            if (key == GLFW.GLFW_KEY_LEFT) viewer = (viewer + n - 1) % n;
            else if (key == GLFW.GLFW_KEY_RIGHT) viewer = (viewer + 1) % n;
            else if (key == GLFW.GLFW_KEY_ESCAPE) viewer = -1;
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    protected void onBack() {
        minecraft.setScreen(new FeedScreen(true));
    }

    @Override
    public void onClose() {
        onBack();
    }

    @Override
    public void removed() {
        PacketDistributor.sendToServer(new Packets.OpenPost(""));
    }

    @Override
    public void onNotice(String key, boolean ok) {
        if ("deleted".equals(key)) {
            FeedScreen feed = new FeedScreen(true);
            minecraft.setScreen(feed);
            feed.toast(Component.translatable("notice.rhodesterminal.deleted"), true);
            return;
        }
        super.onNotice(key, ok);
    }

    @Override
    public void onDetailSync() {
        if (!ClientState.detailExists()) toast(Component.translatable("post.rhodesterminal.deleted"), false);
    }

    @Override
    public void onFeedSync(int oldCount, int newCount) {
        // 有人改名/改头像时服务端会重发列表，顺便刷新详情
        PacketDistributor.sendToServer(new Packets.OpenPost(postId));
    }
}
