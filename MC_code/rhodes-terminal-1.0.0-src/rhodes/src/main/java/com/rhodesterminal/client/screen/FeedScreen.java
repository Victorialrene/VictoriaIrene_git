package com.rhodesterminal.client.screen;

import com.rhodesterminal.client.ClientAccount;
import com.rhodesterminal.client.render.Avatars;
import com.rhodesterminal.client.render.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * 主界面：顶栏 + 筛选标签 + 可滚动的动态卡片流。
 * 目前卡片是本地示例数据，发帖/同步是下一步要接的服务端功能。
 */
public class FeedScreen extends TerminalScreen {
    private static final int TOP_BAR = 28, CHIP_ROW = 22;
    private static final int PAD = 10, GAP = 8, IMAGE_H = 64;

    private record Post(String author, int avatar, Component time, Component body, Component image, int likes, boolean mine) {}

    private final List<Post> posts = new ArrayList<>();
    private final List<Boolean> liked = new ArrayList<>();
    private final List<int[]> likeHitboxes = new ArrayList<>(); // [x1,y1,x2,y2,index]
    private final List<int[]> chipHitboxes = new ArrayList<>();

    private int filter;          // 0 全部, 1 我的
    private double scroll, scrollTarget;
    private int contentHeight;

    public FeedScreen() {
        super(Component.translatable("screen.rhodesterminal.feed"));
        String me = ClientAccount.name();
        posts.add(new Post("PRTS", 7, Component.translatable("feed.rhodesterminal.time.now"),
                Component.translatable("feed.rhodesterminal.sample.welcome", me), null, 0, false));
        posts.add(new Post(me, ClientAccount.avatar(), Component.translatable("feed.rhodesterminal.time.now"),
                Component.translatable("feed.rhodesterminal.sample.first"), null, 0, true));
        posts.add(new Post(Component.translatable("feed.rhodesterminal.author.logistics").getString(), 2,
                Component.translatable("feed.rhodesterminal.time.min", 12),
                Component.translatable("feed.rhodesterminal.sample.logistics"),
                Component.translatable("feed.rhodesterminal.image.photo"), 24, false));
        posts.add(new Post(Component.translatable("feed.rhodesterminal.author.medical").getString(), 4,
                Component.translatable("feed.rhodesterminal.time.hour", 2),
                Component.translatable("feed.rhodesterminal.sample.medical"), null, 57, false));
        posts.add(new Post(Component.translatable("feed.rhodesterminal.author.engineering").getString(), 6,
                Component.translatable("feed.rhodesterminal.time.hour", 5),
                Component.translatable("feed.rhodesterminal.sample.engineering"),
                Component.translatable("feed.rhodesterminal.image.blueprint"), 103, false));
        for (int i = 0; i < posts.size(); i++) liked.add(false);
    }

    private int columnWidth() {
        return Math.min(330, width - 30);
    }

    private int columnX() {
        return (width - columnWidth()) / 2;
    }

    private int listTop() {
        return TOP_BAR + CHIP_ROW + 4;
    }

    private boolean visible(Post p) {
        return filter == 0 || p.mine();
    }

    private int cardHeight(Post p, int w) {
        int textW = w - PAD * 2 - 30;
        int lines = font.split(p.body(), textW).size();
        int h = PAD + 22 + lines * 10;
        if (p.image() != null) h += 4 + IMAGE_H;
        return h + 18 + PAD / 2;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        scroll += (scrollTarget - scroll) * 0.35;

        int w = columnWidth(), x = columnX();
        int top = listTop(), bottom = height - 16;

        // ---- 卡片列表（裁剪在列表区域内）----
        likeHitboxes.clear();
        g.enableScissor(0, top, width, bottom);
        int y = top + 4 - (int) Math.round(scroll);
        int shown = 0;
        for (int i = 0; i < posts.size(); i++) {
            Post p = posts.get(i);
            if (!visible(p)) continue;
            int h = cardHeight(p, w);
            float appear = Ui.easeOut((sinceOpen() - 0.15f - shown * 0.07f) / 0.35f);
            int dy = Math.round((1f - appear) * 14);
            if (appear > 0f && y + h > top && y < bottom) drawCard(g, p, i, x, y + dy, w, h, mouseX, mouseY, appear);
            y += h + GAP;
            shown++;
        }
        if (shown == 0) {
            g.drawCenteredString(font, Component.translatable("feed.rhodesterminal.empty"), width / 2, top + 30, 0xFF555555);
        }
        g.disableScissor();
        contentHeight = y + (int) Math.round(scroll) - top;
        clampScroll();

        drawTopBar(g, mouseX, mouseY);
        drawChips(g, mouseX, mouseY);
        renderFadeIn(g);
    }

    private void drawCard(GuiGraphics g, Post p, int index, int x, int y, int w, int h, int mx, int my, float a) {
        Ui.roundRect(g, x + 2, y + 3, w, h, 4, Ui.alpha(0x22000000, a));
        Ui.roundRect(g, x, y, w, h, 4, Ui.alpha(0xF5FBFBFB, a));
        g.fill(x, y + 6, x + 2, y + 22, Ui.alpha(p.mine() ? 0xFFE0B341 : 0xFF1A1A1A, a)); // 左侧标记条

        Avatars.draw(g, x + PAD + 11, y + PAD + 10, 11, p.avatar(), 0);
        int tx = x + PAD + 30;
        g.drawString(font, p.author(), tx, y + PAD + 1, Ui.alpha(0xFF141414, a), false);
        g.drawString(font, p.time(), tx, y + PAD + 12, Ui.alpha(0xFF8C8C8C, a), false);

        int by = y + PAD + 24;
        for (FormattedCharSequence line : font.split(p.body(), w - PAD * 2 - 30)) {
            g.drawString(font, line, tx, by, Ui.alpha(0xFF2A2A2A, a), false);
            by += 10;
        }
        if (p.image() != null) {
            by += 4;
            int iw = w - PAD * 2 - 30;
            // 图片占位：深灰底 + 斜条纹
            g.fill(tx, by, tx + iw, by + IMAGE_H, Ui.alpha(0xFF2B2D30, a));
            g.enableScissor(tx, by, tx + iw, by + IMAGE_H);
            for (int s = -IMAGE_H; s < iw; s += 8) {
                for (int k = 0; k < IMAGE_H; k += 2) g.fill(tx + s + k, by + k, tx + s + k + 2, by + k + 2, Ui.alpha(0xFF34373B, a));
            }
            g.disableScissor(); // 出栈后自动回到列表区域的裁剪
            g.drawCenteredString(font, p.image(), tx + iw / 2, by + IMAGE_H / 2 - 4, Ui.alpha(0xFFBFBFBF, a));
            by += IMAGE_H;
        }

        // 底部：点赞
        boolean isLiked = liked.get(index);
        int likes = p.likes() + (isLiked ? 1 : 0);
        String heart = (isLiked ? "\u2665 " : "\u2661 ") + likes;
        int hx = tx, hy = by + 6;
        int hw = font.width(heart);
        boolean hover = mx >= hx - 2 && mx <= hx + hw + 2 && my >= hy - 2 && my <= hy + 10;
        int heartColor = isLiked ? 0xFFD23B3B : hover ? 0xFF333333 : 0xFF8C8C8C;
        g.drawString(font, heart, hx, hy, Ui.alpha(heartColor, a), false);
        likeHitboxes.add(new int[]{hx - 2, hy - 2, hx + hw + 2, hy + 10, index});
    }

    private void drawTopBar(GuiGraphics g, int mx, int my) {
        g.fill(0, 0, width, TOP_BAR, 0xEE121212);
        g.fill(0, TOP_BAR, width, TOP_BAR + 1, 0xFFE0B341);
        g.drawString(font, Component.translatable("feed.rhodesterminal.title"), 10, 6, 0xFFFFFFFF, false);
        g.drawString(font, "RHODES ISLAND COMMUNICATION CHANNEL", 10, 17, 0xFF7A7A7A, false);

        String name = ClientAccount.name();
        int nw = font.width(name);
        Avatars.draw(g, width - 18, TOP_BAR / 2f, 9, ClientAccount.avatar(), 0xFFE0B341);
        g.drawString(font, name, width - 32 - nw, 10, 0xFFEFEFEF, false);
    }

    private void drawChips(GuiGraphics g, int mx, int my) {
        chipHitboxes.clear();
        Component[] labels = {
                Component.translatable("feed.rhodesterminal.filter.all"),
                Component.translatable("feed.rhodesterminal.filter.mine")};
        int x = columnX(), y = TOP_BAR + 6;
        for (int i = 0; i < labels.length; i++) {
            int w = font.width(labels[i]) + 14;
            boolean sel = filter == i;
            boolean hover = mx >= x && mx < x + w && my >= y && my < y + 14;
            Ui.roundRect(g, x, y, w, 14, 7, sel ? 0xFF161616 : hover ? 0xCCFFFFFF : 0x99FFFFFF);
            g.drawString(font, labels[i], x + 7, y + 3, sel ? 0xFFFFFFFF : 0xFF333333, false);
            chipHitboxes.add(new int[]{x, y, x + w, y + 14, i});
            x += w + 6;
        }
    }

    private void clampScroll() {
        int viewport = height - 16 - listTop();
        double max = Math.max(0, contentHeight - viewport + 8);
        scrollTarget = Mth.clamp(scrollTarget, 0, max);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollTarget -= scrollY * 24;
        clampScroll();
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int[] c : chipHitboxes) {
                if (mouseX >= c[0] && mouseX < c[2] && mouseY >= c[1] && mouseY < c[3]) {
                    filter = c[4];
                    scrollTarget = 0;
                    return true;
                }
            }
            if (mouseY >= listTop() && mouseY < height - 16) {
                for (int[] b : likeHitboxes) {
                    if (mouseX >= b[0] && mouseX <= b[2] && mouseY >= b[1] && mouseY <= b[3]) {
                        liked.set(b[4], !liked.get(b[4]));
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
