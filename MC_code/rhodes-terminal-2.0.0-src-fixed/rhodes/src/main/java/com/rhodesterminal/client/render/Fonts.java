package com.rhodesterminal.client.render;

import com.rhodesterminal.RhodesTerminal;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * 模组自带字体（assets/rhodesterminal/font/）：
 * sans = 思源黑体 SC 常规、bold = 思源黑体 SC 粗体、mono = Source Code Pro、display = 放大绘制用的高采样黑体。
 * 字形缺失时自动回落到原版字体。
 */
public final class Fonts {
    private Fonts() {}

    public static final ResourceLocation SANS = RhodesTerminal.id("sans");
    public static final ResourceLocation BOLD = RhodesTerminal.id("bold");
    public static final ResourceLocation MONO = RhodesTerminal.id("mono");
    public static final ResourceLocation MONO_SMALL = RhodesTerminal.id("mono_small");
    public static final ResourceLocation DISPLAY = RhodesTerminal.id("display");

    public static final Style S_SANS = Style.EMPTY.withFont(SANS);
    public static final Style S_BOLD = Style.EMPTY.withFont(BOLD);
    public static final Style S_MONO = Style.EMPTY.withFont(MONO);

    public static MutableComponent sans(String s) { return Component.literal(s).withStyle(st -> st.withFont(SANS)); }
    public static MutableComponent bold(String s) { return Component.literal(s).withStyle(st -> st.withFont(BOLD)); }
    public static MutableComponent mono(String s) { return Component.literal(s).withStyle(st -> st.withFont(MONO)); }
    public static MutableComponent monoSmall(String s) { return Component.literal(s).withStyle(st -> st.withFont(MONO_SMALL)); }
    public static MutableComponent display(String s) { return Component.literal(s).withStyle(st -> st.withFont(DISPLAY)); }

    public static MutableComponent sans(Component c) { return c.copy().withStyle(st -> st.withFont(SANS)); }
    public static MutableComponent bold(Component c) { return c.copy().withStyle(st -> st.withFont(BOLD)); }
    public static MutableComponent tr(String key, Object... args) { return Component.translatable(key, args).withStyle(st -> st.withFont(SANS)); }
    public static MutableComponent trBold(String key, Object... args) { return Component.translatable(key, args).withStyle(st -> st.withFont(BOLD)); }

    /** 自动换行，最多 maxLines 行（maxLines<=0 不限），超出时最后一行加省略号。 */
    public static List<FormattedCharSequence> wrap(Font font, Component text, int width, int maxLines) {
        List<FormattedText> lines = font.getSplitter().splitLines(text, Math.max(10, width), Style.EMPTY);
        List<FormattedCharSequence> out = new ArrayList<>();
        int n = maxLines > 0 ? Math.min(maxLines, lines.size()) : lines.size();
        for (int i = 0; i < n; i++) {
            FormattedText line = lines.get(i);
            if (maxLines > 0 && i == n - 1 && lines.size() > maxLines) {
                FormattedText dots = FormattedText.of("\u2026", text.getStyle());
                int dw = font.width(dots);
                line = FormattedText.composite(font.substrByWidth(line, width - dw), dots);
            }
            out.add(Language.getInstance().getVisualOrder(line));
        }
        return out;
    }

    /** 单行截断。 */
    public static FormattedCharSequence ellipsize(Font font, Component text, int width) {
        if (font.width(text) <= width) return text.getVisualOrderText();
        FormattedText dots = FormattedText.of("\u2026", text.getStyle());
        return Language.getInstance().getVisualOrder(FormattedText.composite(font.substrByWidth(text, width - font.width(dots)), dots));
    }

    /** “刚刚 / 5 分钟前 / 3 小时前 / 2 天前 / 2026-12-01” */
    public static MutableComponent timeAgo(long at) {
        long d = Math.max(0, System.currentTimeMillis() - at) / 1000;
        if (d < 60) return tr("time.rhodesterminal.now");
        if (d < 3600) return tr("time.rhodesterminal.min", d / 60);
        if (d < 86400) return tr("time.rhodesterminal.hour", d / 3600);
        if (d < 86400 * 7) return tr("time.rhodesterminal.day", d / 86400);
        return sans(new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date(at)));
    }
}
