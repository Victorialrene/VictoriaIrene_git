package com.rhodesterminal.client.screen;

import com.rhodesterminal.client.ClientState;
import com.rhodesterminal.client.image.RemoteImages;
import com.rhodesterminal.client.render.Avatars;
import com.rhodesterminal.client.render.Fonts;
import com.rhodesterminal.client.render.Ui;
import com.rhodesterminal.network.Packets;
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

/**
 * 动态主页：瀑布流卡片（Text. / Pic.），左下角筛选、右下角发动态、右上角个人档案。
 * 卡片样式参考 RICC：白色圆角卡片，顶部一条等宽字体标签；纯文字动态是青色头图，带图动态直接铺图。
 */
public class FeedScreen extends TerminalScreen {
    private static final int CARD_W = 172, GAP = 12, TOP = 50, STRIP = 12, TEAL_H = 74, FOOT = 24, R = 8;

    /** 打开后跳过 Loading 动画（从详情页返回时）。 */
    private final boolean skipLoading;
    private static int filter; // 0 全部, 1 我的（跨界面保留）
    private static double savedScroll;

    private double scroll, scrollTarget;
    private int contentBottom;
    private long loadedAt = -1;
    private boolean refreshing;
    private float overscroll;

    private record Card(PostView post, int x, int y, int h, int imgH, List<FormattedCharSequence> body, FormattedCharSequence title) {}
    private final List<Card> cards = new ArrayList<>();
    private int layoutKey = Integer.MIN_VALUE;

    private final List<int[]> likeHits = new ArrayList<>();   // x1,y1,x2,y2,cardIndex
    private int hoverCard = -1;

    public FeedScreen() {
        this(false);
    }

    public FeedScreen(boolean skipLoading) {
        super(Component.translatable("screen.rhodesterminal.feed"));
        this.skipLoading = skipLoading;
        if (skipLoading) scroll = scrollTarget = savedScroll;
    }

    private boolean helloSent;

    @Override
    protected void init() {
        layoutKey = Integer.MIN_VALUE;
        if (!skipLoading && !helloSent) {
            helloSent = true;
            PacketDistributor.sendToServer(Packets.Hello.INSTANCE);
        }
    }

    @Override
    public void removed() {
        savedScroll = scrollTarget;
    }

    // ------------------------------------------------------------------ 布局

    private int cardW() {
        return Math.min(CARD_W, width - 24);
    }

    private int columns() {
        return Mth.clamp((width - 40 + GAP) / (cardW() + GAP), 1, 3);
    }

    private List<PostView> visiblePosts() {
        List<PostView> out = new ArrayList<>();
        for (PostView p : ClientState.feed()) {
            if (filter == 0 || p.author().equals(ClientState.self())) out.add(p);
        }
        return out;
    }

    private void relayoutIfNeeded() {
        int key = ((ClientState.feedGen() * 31 + RemoteImages.generation()) * 31 + width) * 31 + height + filter * 7;
        if (key == layoutKey) return;
        layoutKey = key;
        cards.clear();
        int w = cardW(), cols = columns();
        int x0 = (width - (cols * w + (cols - 1) * GAP)) / 2;
        int[] colY = new int[cols];
        for (int i = 0; i < cols; i++) colY[i] = TOP;
        int textW = w - 20;

        for (PostView p : visiblePosts()) {
            int c = 0;
            for (int i = 1; i < cols; i++) if (colY[i] < colY[c]) c = i;
            int h = STRIP, imgH = 0;
            List<FormattedCharSequence> body;
            FormattedCharSequence title = null;
            if (!p.images().isEmpty()) {
                RemoteImages.Img img = RemoteImages.peek(p.images().get(0));
                float aspect = img != null && img.ready() ? img.aspect() : 0.75f;
                imgH = Math.round(w * Mth.clamp(aspect, 0.56f, 1.35f));
                h += imgH;
                body = p.text().isEmpty() ? List.of() : Fonts.wrap(font, Fonts.sans(p.text()), textW, 3);
                if (!body.isEmpty()) h += 2 + body.size() * 11;
            } else {
                h += TEAL_H;
                String text = p.text();
                int nl = text.indexOf('\n');
                String first = nl < 0 ? text : text.substring(0, nl);
                String rest = nl < 0 ? "" : text.substring(nl + 1).strip();
                // 只有一行时：短句当标题，长句直接当正文
                if (rest.isEmpty() && font.width(Fonts.bold(first)) > textW) {
                    body = Fonts.wrap(font, Fonts.sans(first), textW, 3);
                } else {
                    title = Fonts.ellipsize(font, Fonts.bold(first), textW);
                    body = rest.isEmpty() ? List.of() : Fonts.wrap(font, Fonts.sans(rest), textW, 2);
                    h += 13;
                }
                h += 4 + body.size() * 11;
            }
            h += FOOT;
            cards.add(new Card(p, x0 + c * (w + GAP), colY[c], h, imgH, body, title));
            colY[c] += h + GAP;
        }
        contentBottom = TOP;
        for (int y : colY) contentBottom = Math.max(contentBottom, y);
        clampScroll();
    }

    private void clampScroll() {
        double max = Math.max(0, contentBottom - height + 60);
        scrollTarget = Mth.clamp(scrollTarget, 0, max);
    }

    // ------------------------------------------------------------------ 绘制

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        relayoutIfNeeded();
        scroll += (scrollTarget - scroll) * 0.3;
        overscroll *= 0.9f;

        boolean loaded = ClientState.feedLoaded();
        if (loaded && loadedAt < 0) loadedAt = Util.getMillis();
        float sinceLoaded = loadedAt < 0 ? 0 : (Util.getMillis() - loadedAt) / 1000f;
        boolean showCards = skipLoading || (loaded && sinceLoaded > 0.25f && sinceOpen() > 0.8f);

        likeHits.clear();
        hoverCard = -1;
        if (showCards) {
            float base = skipLoading ? sinceOpen() : Math.min(sinceOpen() - 0.8f, sinceLoaded - 0.25f);
            int off = (int) Math.round(scroll);
            for (int i = 0; i < cards.size(); i++) {
                Card c = cards.get(i);
                int y = c.y - off;
                if (y > height || y + c.h < 0) continue;
                float appear = Ui.easeOut((base - Math.min(i, 8) * 0.06f) / 0.4f);
                if (appear <= 0f) continue;
                boolean hover = Ui.in(mx, my, c.x, y, cardW(), c.h) && !overlayHit(mx, my);
                if (hover) hoverCard = i;
                drawCard(g, c, i, y + Math.round((1f - appear) * 18), hover, mx, my, appear);
            }
            if (cards.isEmpty()) {
                Component msg = Fonts.tr(filter == 0 ? "feed.rhodesterminal.empty" : "feed.rhodesterminal.empty_mine");
                int w = font.width(msg) + 30;
                Ui.roundRect(g, (width - w) / 2, height / 2 - 14, w, 28, 14, 0xE6FFFFFF);
                g.drawString(font, msg, (width - font.width(msg)) / 2, height / 2 - 4, Ui.GRAY, false);
            }
        }

        renderHeader(g, mx, my);
        drawProfileChip(g, mx, my);
        drawFilter(g, mx, my);
        drawCompose(g, mx, my);
        if (!showCards || sinceLoaded < 0.6f && !skipLoading) drawLoading(g, loaded, sinceLoaded);
        renderToast(g);
        renderFadeIn(g);
    }

    private void drawCard(GuiGraphics g, Card c, int index, int y, boolean hover, int mx, int my, float a) {
        PostView p = c.post;
        int x = c.x, w = cardW(), h = c.h;
        if (hover) y -= 1;
        Ui.shadow(g, x, y, w, h, R, hover ? 1.8f : 1f);
        Ui.roundRect(g, x, y, w, h, R, Ui.alpha(Ui.CARD, a));
        boolean pic = !p.images().isEmpty();
        g.drawString(font, Fonts.monoSmall(pic ? "Pic." : "Text."), x + 9, y + 3, Ui.alpha(0xFF7D8186, a), false);
        if (pic && p.images().size() > 1) {
            Component n = Fonts.monoSmall("1/" + p.images().size());
            g.drawString(font, n, x + w - 9 - font.width(n), y + 3, Ui.alpha(0xFF7D8186, a), false);
        }
        int top = y + STRIP;
        int ty;

        if (pic) {
            RemoteImages.Img img = RemoteImages.get(p.images().get(0));
            if (img != null && img.ready()) {
                Ui.imageCover(g, img.tex, img.width, img.height, x, top, w, c.imgH, a);
            } else {
                g.fill(x, top, x + w, top + c.imgH, Ui.alpha(0xFFE7EAEC, a));
                Ui.logo(g, x + w / 2f, top + c.imgH / 2f, 26, Ui.alpha(img != null && img.failed() ? 0xFFE0A0A0 : 0xFFC9CED2, a));
            }
            // 顶部暗角让名字看得清，底部渐变成白色
            Ui.vGradient(g, x, top, w, 34, Ui.alpha(0x66000000, a), 0x00000000);
            int fade = Math.min(26, c.imgH / 3);
            Ui.vGradient(g, x, top + c.imgH - fade, w, fade, 0x00FFFFFF, Ui.alpha(0xFFFFFFFF, a));
            Avatars.draw(g, x + 19, top + 15, 9, p.authorAvatar(), Ui.alpha(0xFFFFFFFF, a));
            g.drawString(font, Fonts.ellipsize(font, Fonts.bold(p.authorName()), w - 44), x + 33, top + 11, Ui.alpha(0xFFFFFFFF, a), true);
            ty = top + c.imgH + 2;
        } else {
            g.fill(x, top, x + w, top + TEAL_H, Ui.alpha(Ui.TEAL, a));
            // 水印标志 + 位置文字（截图里的 “Medical Department (Custom Location)”）
            Ui.logo(g, x + 34, top + 46, 44, Ui.alpha(0x55FFFFFF, a));
            g.fill(x + 50, top + 41, x + 70, top + 42, Ui.alpha(0xAAFFFFFF, a));
            String[] loc = splitLocation(p.location());
            g.drawString(font, Fonts.ellipsize(font, Fonts.mono(loc[0]), w - 80), x + 74, top + 32, Ui.alpha(0xFFFFFFFF, a), false);
            g.drawString(font, Fonts.ellipsize(font, Fonts.mono(loc[1]), w - 80), x + 74, top + 43, Ui.alpha(0xFFFFFFFF, a), false);
            g.drawString(font, Fonts.monoSmall("* * *"), x + 46, top + 56, Ui.alpha(0x88FFFFFF, a), false);
            Ui.vGradient(g, x, top + TEAL_H - 18, w, 18, 0x00FFFFFF, Ui.alpha(0xFFFFFFFF, a));
            Avatars.draw(g, x + 19, top + 14, 9, p.authorAvatar(), Ui.alpha(0xFFFFFFFF, a));
            g.drawString(font, Fonts.ellipsize(font, Fonts.bold(p.authorName()), w - 44), x + 33, top + 10, Ui.alpha(0xFFFFFFFF, a), false);
            ty = top + TEAL_H + 2;
            if (c.title != null) {
                g.drawString(font, c.title, x + 10, ty, Ui.alpha(Ui.INK, a), false);
                ty += 13;
            }
        }
        for (FormattedCharSequence line : c.body) {
            g.drawString(font, line, x + 10, ty, Ui.alpha(pic || c.title == null ? Ui.TEXT : Ui.GRAY, a), false);
            ty += 11;
        }

        // 底栏：点赞 / 评论 / 时间
        int fy = y + h - FOOT + 4;
        int lx = x + 10;
        boolean likeHover = Ui.in(mx, my, lx - 2, fy - 2, 46, 18);
        if (p.liked()) {
            Ui.disc(g, lx + 7, fy + 7, 7.5f, Ui.alpha(Ui.TEAL, a));
            Ui.logo(g, lx + 7, fy + 7, 10, Ui.alpha(0xFFFFFFFF, a));
        } else {
            Ui.disc(g, lx + 7, fy + 7, 7.5f, Ui.alpha(likeHover ? Ui.TEAL : 0xFFB0B4B8, a));
            Ui.disc(g, lx + 7, fy + 7, 6.5f, Ui.alpha(0xFFFFFFFF, a));
            Ui.logo(g, lx + 7, fy + 7, 10, Ui.alpha(likeHover ? Ui.TEAL : 0xFF9A9EA2, a));
        }
        Component likeText = p.likes() == 0 ? Fonts.trBold("feed.rhodesterminal.like") : Fonts.bold(String.valueOf(p.likes()));
        g.drawString(font, likeText, lx + 19, fy + 3, Ui.alpha(p.liked() ? Ui.TEAL_DARK : 0xFF55595D, a), false);
        likeHits.add(new int[]{lx - 2, fy - 2, lx + 21 + font.width(likeText), fy + 16, index});

        int cx = lx + 28 + font.width(likeText);
        Ui.bubble(g, cx, fy + 3, Ui.alpha(0xFF9A9EA2, a));
        g.drawString(font, Fonts.bold(String.valueOf(p.comments())), cx + 15, fy + 3, Ui.alpha(0xFF55595D, a), false);

        Component time = Fonts.timeAgo(p.createdAt());
        g.drawString(font, time, x + w - 10 - font.width(time), fy + 3, Ui.alpha(Ui.LIGHT, a), false);
    }

    static String[] splitLocation(String loc) {
        if (loc == null || loc.isEmpty()) return new String[]{"Rhodes Island", "(Custom Location)"};
        int i = loc.indexOf(" (");
        return i < 0 ? new String[]{loc, ""} : new String[]{loc.substring(0, i), loc.substring(i + 1)};
    }

    // ---- 右上角：我的档案
    private int[] profileBox() {
        Component n = Fonts.bold(ClientState.name());
        int w = Math.min(140, font.width(n)) + 40;
        return new int[]{width - w - 8, HEADER_Y + 2, w, 26};
    }

    private void drawProfileChip(GuiGraphics g, int mx, int my) {
        int[] b = profileBox();
        boolean hover = Ui.in(mx, my, b[0], b[1], b[2], b[3]);
        Ui.shadow(g, b[0], b[1], b[2], b[3], 13, 1f);
        Ui.roundRect(g, b[0], b[1], b[2], b[3], 13, hover ? 0xFFF3FBFB : Ui.CARD);
        Avatars.draw(g, b[0] + 14, b[1] + 13, 9, ClientState.avatar());
        g.drawString(font, Fonts.ellipsize(font, Fonts.bold(ClientState.name()), 140), b[0] + 28, b[1] + 9, Ui.INK, false);
    }

    // ---- 左下角：筛选（截图里的四个小球 + “全部”）
    private int[] filterBox() {
        return new int[]{14, height - 82, 70, 44};
    }

    private void drawFilter(GuiGraphics g, int mx, int my) {
        int[] b = filterBox();
        boolean hover = Ui.in(mx, my, b[0], b[1], b[2], b[3]);
        float cx = b[0] + 22, cy = b[1] + 24;
        float bob = hover ? (float) Math.sin(Util.getMillis() / 160.0) * 1.2f : 0f;
        Ui.disc(g, cx - 7, cy - 7 + bob, 8, Ui.TEAL);
        Ui.disc(g, cx + 8, cy - 8 - bob, 8, filter == 1 ? 0xFF2B2D30 : Ui.TEAL);
        Ui.disc(g, cx - 7, cy + 8 - bob, 8, Ui.TEAL);
        Ui.disc(g, cx + 8, cy + 7 + bob, 8, filter == 1 ? Ui.TEAL : 0xFF2B2D30);
        Component label = Fonts.trBold(filter == 0 ? "feed.rhodesterminal.filter.all" : "feed.rhodesterminal.filter.mine");
        int lw = font.width(label) + 14;
        Ui.roundRect(g, b[0] + 30, b[1] + 2, lw, 15, 7, Ui.CARD);
        g.drawString(font, label, b[0] + 37, b[1] + 6, Ui.INK, false);
    }

    // ---- 右下角：发动态
    private int[] composeBox() {
        return new int[]{width - 52, height - 56, 36, 36};
    }

    private void drawCompose(GuiGraphics g, int mx, int my) {
        int[] b = composeBox();
        boolean hover = Ui.in(mx, my, b[0], b[1], b[2], b[3]);
        float cx = b[0] + 18, cy = b[1] + 18;
        for (int i = 3; i >= 1; i--) Ui.disc(g, cx, cy + 2, 18 + i * 2, Ui.alpha(Ui.TEAL, 0.08f));
        Ui.disc(g, cx, cy, 18, hover ? Ui.TEAL_DARK : Ui.TEAL);
        Ui.plus(g, Math.round(cx), Math.round(cy), 7, 2, 0xFFFFFFFF);
        if (hover) {
            Component t = Fonts.trBold("feed.rhodesterminal.compose");
            int w = font.width(t) + 16;
            Ui.roundRect(g, b[0] - w - 6, b[1] + 10, w, 16, 8, Ui.CARD);
            g.drawString(font, t, b[0] - w + 2, b[1] + 14, Ui.INK, false);
        }
    }

    private boolean overlayHit(double mx, double my) {
        int[] p = profileBox(), f = filterBox(), c = composeBox();
        return Ui.in(mx, my, HEADER_X, HEADER_Y, 220, HEADER_H) || Ui.in(mx, my, p[0], p[1], p[2], p[3])
                || Ui.in(mx, my, f[0], f[1], f[2], f[3]) || Ui.in(mx, my, c[0], c[1], c[2], c[3]);
    }

    // ---- 截图 1 的 Loading 画面
    private void drawLoading(GuiGraphics g, boolean loaded, float sinceLoaded) {
        float t = sinceOpen();
        int pct = loaded ? Math.min(100, 70 + Math.round(sinceLoaded * 300)) : Math.min(95, Math.round(t * 90));
        float fade = loaded ? Math.max(0f, 1f - Math.max(0f, sinceLoaded - 0.25f) / 0.35f) : 1f;
        if (fade <= 0f) return;
        int line = height / 2 + 26;
        float s = Math.max(2f, Math.min(5f, width / 120f));
        g.pose().pushPose();
        g.pose().translate(16, line - 9 * s, 0);
        g.pose().scale(s, s, 1f);
        g.drawString(font, Fonts.display("Loading"), 0, 0, Ui.alpha(Ui.TEAL, fade), false);
        g.pose().popPose();
        Component num = Fonts.display(String.valueOf(pct));
        g.pose().pushPose();
        g.pose().translate(width - 16 - font.width(num) * s, line - 9 * s, 0);
        g.pose().scale(s, s, 1f);
        g.drawString(font, num, 0, 0, Ui.alpha(Ui.TEAL, fade), false);
        g.pose().popPose();
        g.fill(0, line, width, line + 2, Ui.alpha(Ui.TEAL, fade));
    }

    // ------------------------------------------------------------------ 交互

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        if (headerBackHit(mx, my)) { onBack(); return true; }
        if (headerLogoHit(mx, my)) { refresh(); return true; }
        int[] b = profileBox();
        if (Ui.in(mx, my, b[0], b[1], b[2], b[3])) { minecraft.setScreen(new ProfileScreen(false)); return true; }
        b = filterBox();
        if (Ui.in(mx, my, b[0], b[1], b[2], b[3])) {
            filter = 1 - filter;
            scrollTarget = 0;
            return true;
        }
        b = composeBox();
        if (Ui.in(mx, my, b[0], b[1], b[2], b[3])) { minecraft.setScreen(new ComposeScreen()); return true; }

        for (int[] h : likeHits) {
            if (mx >= h[0] && mx < h[2] && my >= h[1] && my < h[3]) {
                PostView p = cards.get(h[4]).post;
                ClientState.localToggleLike(p.id());
                PacketDistributor.sendToServer(new Packets.ToggleLike(p.id()));
                return true;
            }
        }
        if (hoverCard >= 0 && hoverCard < cards.size()) {
            minecraft.setScreen(new PostScreen(cards.get(hoverCard).post.id()));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy > 0 && scrollTarget <= 0.5) {
            overscroll += (float) sy;
            if (overscroll > 3f) { overscroll = 0; refresh(); }
        }
        scrollTarget -= sy * 30;
        clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_R || key == GLFW.GLFW_KEY_F5) { refresh(); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_DOWN) { scrollTarget += height * 0.8; clampScroll(); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_UP) { scrollTarget -= height * 0.8; clampScroll(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    private void refresh() {
        if (refreshing) return;
        refreshing = true;
        PacketDistributor.sendToServer(Packets.Hello.INSTANCE);
    }

    @Override
    public void onFeedSync(int oldCount, int newCount) {
        if (refreshing) {
            refreshing = false;
            if (newCount > oldCount && oldCount >= 0) toast(Component.translatable("feed.rhodesterminal.new_posts", newCount - oldCount), true);
            else toast(Component.translatable("feed.rhodesterminal.latest"), true);
            scrollTarget = 0;
        } else if (oldCount >= 0 && newCount > oldCount && loadedAt > 0) {
            toast(Component.translatable("feed.rhodesterminal.new_posts", newCount - oldCount), true);
        }
    }

    @Override
    public void onProfileSync(Packets.Profile p) {
        if (!p.has()) minecraft.setScreen(new ProfileScreen(true));
    }
}
