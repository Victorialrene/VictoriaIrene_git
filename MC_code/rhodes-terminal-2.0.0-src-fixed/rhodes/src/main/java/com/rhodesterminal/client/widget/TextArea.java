package com.rhodesterminal.client.widget;

import com.rhodesterminal.client.render.Fonts;
import com.rhodesterminal.client.render.Ui;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.StringUtil;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 使用模组字体的输入框（单行/多行通用），支持中文输入法、选择、复制粘贴、自动换行和滚动。
 * 单行模式按回车触发 onSubmit；多行模式回车换行，Ctrl+回车触发 onSubmit。
 */
public class TextArea extends AbstractWidget {
    private static final int PAD_X = 6, PAD_Y = 5, LINE_H = 11;

    private final boolean multiline;
    private final Style style = Fonts.S_SANS;
    private String value = "";
    private int cursor, anchor;
    private int maxChars;
    private double scroll;
    private Component placeholder = Component.empty();
    private Consumer<String> onChange = s -> {};
    private Runnable onSubmit = () -> {};
    private long lastInput = Util.getMillis();
    private int bg = Ui.FIELD;

    private record Line(int start, int end) {}
    private final List<Line> lines = new ArrayList<>();

    public TextArea(int x, int y, int w, int h, int maxChars, boolean multiline) {
        super(x, y, w, h, Component.empty());
        this.maxChars = maxChars;
        this.multiline = multiline;
        relayout();
    }

    public TextArea placeholder(Component c) { this.placeholder = Fonts.sans(c); return this; }
    public TextArea onChange(Consumer<String> c) { this.onChange = c; return this; }
    public TextArea onSubmit(Runnable r) { this.onSubmit = r; return this; }
    public TextArea background(int argb) { this.bg = argb; return this; }
    public void setMaxChars(int m) { this.maxChars = m; }

    public String getValue() { return value; }

    public void setValue(String v) {
        value = v == null ? "" : v;
        if (!multiline) value = value.replace('\n', ' ');
        cursor = anchor = value.length();
        relayout();
        onChange.accept(value);
    }

    public int length() { return value.codePointCount(0, value.length()); }

    private Font font() { return Minecraft.getInstance().font; }

    private int innerW() { return getWidth() - PAD_X * 2; }

    private int textW(String s) { return font().width(FormattedText.of(s, style)); }

    // ------------------------------------------------------------------ 布局

    private void relayout() {
        lines.clear();
        if (multiline) {
            font().getSplitter().splitLines(value, innerW(), style, false, (st, start, end) -> lines.add(new Line(start, end)));
            if (value.isEmpty() || value.charAt(value.length() - 1) == '\n') lines.add(new Line(value.length(), value.length()));
        } else {
            lines.add(new Line(0, value.length()));
        }
        if (lines.isEmpty()) lines.add(new Line(0, 0));
    }

    private int lineOf(int pos) {
        for (int i = 0; i < lines.size(); i++) {
            Line l = lines.get(i);
            if (pos >= l.start && pos <= l.end) {
                // 位于软换行边界时归到下一行
                if (pos == l.end && i + 1 < lines.size() && lines.get(i + 1).start == pos) continue;
                return i;
            }
        }
        return lines.size() - 1;
    }

    private int visibleLines() { return Math.max(1, (getHeight() - PAD_Y * 2 + 2) / LINE_H); }

    private void ensureCursorVisible() {
        if (multiline) {
            int li = lineOf(cursor);
            int top = (int) (scroll / LINE_H);
            if (li < top) scroll = li * LINE_H;
            else if (li >= top + visibleLines()) scroll = (li - visibleLines() + 1) * LINE_H;
            scroll = Math.max(0, Math.min(scroll, Math.max(0, lines.size() - visibleLines()) * LINE_H));
        } else {
            int cx = textW(value.substring(0, cursor));
            if (cx - scroll > innerW() - 2) scroll = cx - innerW() + 2;
            if (cx - scroll < 0) scroll = cx;
            scroll = Math.max(0, scroll);
        }
    }

    // ------------------------------------------------------------------ 编辑

    private boolean hasSelection() { return anchor != cursor; }

    private String selected() { return value.substring(Math.min(anchor, cursor), Math.max(anchor, cursor)); }

    private void insert(String s) {
        if (!multiline) s = s.replace("\r", "").replace('\n', ' ');
        else s = s.replace("\r", "");
        StringBuilder clean = new StringBuilder();
        s.codePoints().forEach(c -> {
            if (c == '\n' || (c != '\u00a7' && c >= 32 && c != 127)) clean.appendCodePoint(c);
        });
        String ins = clean.toString();
        int from = Math.min(anchor, cursor), to = Math.max(anchor, cursor);
        String rest = value.substring(0, from) + value.substring(to);
        int room = maxChars - rest.codePointCount(0, rest.length());
        if (room <= 0) ins = "";
        else if (ins.codePointCount(0, ins.length()) > room) ins = ins.substring(0, ins.offsetByCodePoints(0, room));
        value = value.substring(0, from) + ins + value.substring(to);
        cursor = anchor = from + ins.length();
        changed();
    }

    private void deleteSel() {
        int from = Math.min(anchor, cursor), to = Math.max(anchor, cursor);
        value = value.substring(0, from) + value.substring(to);
        cursor = anchor = from;
        changed();
    }

    private void changed() {
        relayout();
        ensureCursorVisible();
        lastInput = Util.getMillis();
        onChange.accept(value);
    }

    private int prev(int pos) { return pos <= 0 ? 0 : value.offsetByCodePoints(pos, -1); }
    private int next(int pos) { return pos >= value.length() ? value.length() : value.offsetByCodePoints(pos, 1); }

    private void move(int pos, boolean select) {
        cursor = Math.max(0, Math.min(value.length(), pos));
        if (!select) anchor = cursor;
        ensureCursorVisible();
        lastInput = Util.getMillis();
    }

    private int posAtLine(int li, int x) {
        Line l = lines.get(Math.max(0, Math.min(lines.size() - 1, li)));
        String s = value.substring(l.start, l.end);
        int idx = font().getSplitter().plainIndexAtWidth(s, Math.max(0, x), style);
        int pos = l.start + Math.min(idx, s.length());
        if (pos == l.end && l.end > l.start && value.charAt(l.end - 1) == '\n') pos = l.end - 1;
        return pos;
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (!isFocused() || !active) return false;
        if (StringUtil.isAllowedChatCharacter(c)) {
            insert(Character.toString(c));
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!isFocused() || !active) return false;
        boolean shift = Screen.hasShiftDown();
        var kb = Minecraft.getInstance().keyboardHandler;
        if (Screen.isSelectAll(key)) { anchor = 0; cursor = value.length(); return true; }
        if (Screen.isCopy(key)) { if (hasSelection()) kb.setClipboard(selected()); return true; }
        if (Screen.isCut(key)) { if (hasSelection()) { kb.setClipboard(selected()); deleteSel(); } return true; }
        if (Screen.isPaste(key)) { insert(kb.getClipboard()); return true; }
        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (!multiline || Screen.hasControlDown()) onSubmit.run();
                else insert("\n");
                return true;
            }
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (hasSelection()) deleteSel();
                else if (cursor > 0) { anchor = Screen.hasControlDown() ? wordLeft(cursor) : prev(cursor); deleteSel(); }
                return true;
            }
            case GLFW.GLFW_KEY_DELETE -> {
                if (hasSelection()) deleteSel();
                else if (cursor < value.length()) { anchor = next(cursor); deleteSel(); }
                return true;
            }
            case GLFW.GLFW_KEY_LEFT -> { move(!shift && hasSelection() ? Math.min(anchor, cursor) : Screen.hasControlDown() ? wordLeft(cursor) : prev(cursor), shift); return true; }
            case GLFW.GLFW_KEY_RIGHT -> { move(!shift && hasSelection() ? Math.max(anchor, cursor) : Screen.hasControlDown() ? wordRight(cursor) : next(cursor), shift); return true; }
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN -> {
                if (!multiline) return false;
                int li = lineOf(cursor);
                Line l = lines.get(li);
                int x = textW(value.substring(l.start, cursor));
                move(posAtLine(li + (key == GLFW.GLFW_KEY_UP ? -1 : 1), x), shift);
                return true;
            }
            case GLFW.GLFW_KEY_HOME -> { move(multiline ? lines.get(lineOf(cursor)).start : 0, shift); return true; }
            case GLFW.GLFW_KEY_END -> {
                if (!multiline) { move(value.length(), shift); return true; }
                Line l = lines.get(lineOf(cursor));
                int e = l.end;
                if (e > l.start && value.charAt(e - 1) == '\n') e--;
                move(e, shift);
                return true;
            }
            case GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_TAB -> { return false; }
            default -> {
                // 吃掉普通按键，避免触发界面快捷键（比如再按一次 O 关闭终端）
                return key >= GLFW.GLFW_KEY_SPACE && key <= GLFW.GLFW_KEY_GRAVE_ACCENT;
            }
        }
    }

    private int wordLeft(int p) {
        while (p > 0 && Character.isWhitespace(value.charAt(p - 1))) p--;
        while (p > 0 && !Character.isWhitespace(value.charAt(p - 1))) p--;
        return p;
    }

    private int wordRight(int p) {
        while (p < value.length() && !Character.isWhitespace(value.charAt(p))) p++;
        while (p < value.length() && Character.isWhitespace(value.charAt(p))) p++;
        return p;
    }

    @Override
    public void onClick(double mx, double my) {
        int li = multiline ? (int) ((my - getY() - PAD_Y + scroll) / LINE_H) : 0;
        int x = (int) (mx - getX() - PAD_X + (multiline ? 0 : scroll));
        move(posAtLine(li, x), Screen.hasShiftDown());
    }

    @Override
    protected void onDrag(double mx, double my, double dx, double dy) {
        int li = multiline ? (int) ((my - getY() - PAD_Y + scroll) / LINE_H) : 0;
        int x = (int) (mx - getX() - PAD_X + (multiline ? 0 : scroll));
        move(posAtLine(li, x), true);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (!multiline || !isMouseOver(mx, my)) return false;
        scroll = Math.max(0, Math.min(scroll - sy * LINE_H * 2, Math.max(0, lines.size() - visibleLines()) * LINE_H));
        return true;
    }

    // ------------------------------------------------------------------ 绘制

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float pt) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        Ui.roundRect(g, x, y, w, h, Math.min(8, h / 2), bg);
        if (isFocused()) {
            g.fill(x + 6, y + h - 1, x + w - 6, y + h, Ui.TEAL);
        }
        Font font = font();
        g.enableScissor(x + 2, y + 1, x + w - 2, y + h - 1);
        if (value.isEmpty()) {
            g.drawString(font, placeholder, x + PAD_X, y + (multiline ? PAD_Y : (h - 8) / 2), Ui.LIGHT, false);
        }
        int selFrom = Math.min(anchor, cursor), selTo = Math.max(anchor, cursor);
        int baseY = multiline ? y + PAD_Y - (int) scroll : y + (h - 8) / 2;
        int baseX = x + PAD_X - (multiline ? 0 : (int) scroll);
        for (int i = 0; i < lines.size(); i++) {
            Line l = lines.get(i);
            int ly = baseY + (multiline ? i * LINE_H : 0);
            if (ly + LINE_H < y || ly > y + h) continue;
            String s = value.substring(l.start, l.end).replace("\n", "");
            if (selFrom != selTo && selTo > l.start && selFrom < l.end) {
                int a = Math.max(selFrom, l.start), b = Math.min(selTo, l.end);
                int sx1 = baseX + textW(value.substring(l.start, a).replace("\n", ""));
                int sx2 = baseX + textW(value.substring(l.start, b).replace("\n", ""));
                g.fill(sx1, ly - 1, Math.max(sx2, sx1 + 2), ly + 9, 0x5522C7C9);
            }
            g.drawString(font, Language.getInstance().getVisualOrder(FormattedText.of(s, style)), baseX, ly, Ui.TEXT, false);
        }
        if (isFocused() && ((Util.getMillis() - lastInput) / 500) % 2 == 0) {
            int li = lineOf(cursor);
            Line l = lines.get(li);
            int cx = baseX + textW(value.substring(l.start, cursor).replace("\n", ""));
            int cy = baseY + (multiline ? li * LINE_H : 0);
            g.fill(cx, cy - 1, cx + 1, cy + 9, Ui.TEAL_DARK);
        }
        g.disableScissor();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, Component.literal(value));
    }
}
