package com.rhodesterminal.client.screen;

import com.rhodesterminal.client.ClientAccount;
import com.rhodesterminal.client.RhodesTerminalClient;
import com.rhodesterminal.network.RequestAccountPayload;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 每次打开终端都会看到的 BIOS 自检画面。
 * 时间轴在 net 步骤处等待服务端回复账户状态，收到后决定进入注册页还是主界面。
 */
public class BootScreen extends net.minecraft.client.gui.screens.Screen {
    private static final int GREEN = 0xFF55FF7F, GRAY = 0xFFB8B8B8, WHITE = 0xFFF0F0F0, YELLOW = 0xFFFFD34D, RED = 0xFFFF5555, DIM = 0xFF6A6A6A;
    private static final float T_NET = 1900;      // "连接 PRTS" 这一行出现的时刻 (ms)
    private static final float NET_MIN = 350;     // 这一行至少显示多久
    private static final long TIMEOUT_MS = 6000;

    private float clock;              // 自检时间轴（毫秒，跳过时会加速）
    private long lastFrame = -1;
    private boolean fast;
    private boolean requested;
    private int requestGeneration;
    private long waitStartedReal = -1;
    private Float netDoneAt;          // 服务端回复后时间轴上的时刻
    private boolean failed;
    private boolean switched;

    public BootScreen() {
        super(Component.translatable("screen.rhodesterminal.boot"));
    }

    @Override
    protected void init() {
        if (!requested) {
            requested = true;
            requestGeneration = ClientAccount.generation();
            PacketDistributor.sendToServer(RequestAccountPayload.INSTANCE);
        }
    }

    private boolean responded() {
        return ClientAccount.generation() > requestGeneration;
    }

    private void tickClock() {
        long now = Util.getMillis();
        if (lastFrame < 0) lastFrame = now;
        float dt = Math.min(now - lastFrame, 100);
        lastFrame = now;
        if (failed) return;
        clock += dt * (fast ? 6f : 1f);

        if (netDoneAt == null && clock >= T_NET + NET_MIN) {
            if (responded()) {
                netDoneAt = clock;
            } else {
                clock = T_NET + NET_MIN; // 停在等待状态
                if (waitStartedReal < 0) waitStartedReal = now;
                if (now - waitStartedReal > TIMEOUT_MS) failed = true;
            }
        }
        if (netDoneAt != null && !switched && clock > netDoneAt + 1150) {
            switched = true;
            minecraft.setScreen(ClientAccount.hasAccount() ? new FeedScreen() : new RegisterScreen());
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xFF050505);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        tickClock();
        super.render(g, mouseX, mouseY, partialTick);

        int x = 12, lh = 11;
        int[] y = {10};
        int statusX = Math.min(width - 70, 300);

        line(g, x, y, lh, 0, "PRTS-BIOS (C) Rhodes Island Terminal Systems", WHITE);
        line(g, x, y, lh, 120, "BIOS Version 4.21.1  Build 1101-RI", GRAY);
        y[0] += lh;
        line(g, x, y, lh, 320, "Processor  : Originium Arts Co-processor @ 3.20 GHz", GRAY);

        // 内存计数动画
        if (clock >= 480) {
            float p = Math.min(1f, (clock - 480) / 700f);
            int kb = (int) (65536 * p) / 64 * 64;
            String mem = "Memory Test: " + kb + "K";
            g.drawString(font, mem, x, y[0], GRAY, false);
            if (p >= 1f) g.drawString(font, " OK", x + font.width(mem), y[0], GREEN, false);
            y[0] += lh;
        }
        y[0] += clock >= 1200 ? lh : 0;
        status(g, x, y, lh, statusX, 1250, "Neural Link Interface", "[  OK  ]", GREEN);
        status(g, x, y, lh, statusX, 1450, "Mounting /prts/registry", "[  OK  ]", GREEN);
        status(g, x, y, lh, statusX, 1650, "Loading UI kernel  RICC-v2", "[  OK  ]", GREEN);

        if (clock >= T_NET) {
            String label;
            int color;
            if (failed) { label = "[ FAIL ]"; color = RED; }
            else if (netDoneAt != null) { label = "[  OK  ]"; color = GREEN; }
            else { label = blink() ? "[ WAIT ]" : "[      ]"; color = YELLOW; }
            statusLine(g, x, y[0], statusX, "Connecting to PRTS node", label, color);
            y[0] += lh;
        }

        if (failed) {
            y[0] += lh;
            g.drawString(font, Component.translatable("boot.rhodesterminal.fail"), x, y[0], RED, false);
            y[0] += lh;
            g.drawString(font, Component.translatable("boot.rhodesterminal.esc"), x, y[0], GRAY, false);
        } else if (netDoneAt != null) {
            float t = clock - netDoneAt;
            if (t >= 200) {
                boolean has = ClientAccount.hasAccount();
                statusLine(g, x, y[0], statusX, "Operator profile",
                        has ? "[ FOUND ]" : "[ NONE ]", has ? GREEN : YELLOW);
                y[0] += lh;
                if (has) {
                    g.drawString(font, "  > " + ClientAccount.name(), x, y[0], WHITE, false);
                    y[0] += lh;
                }
            }
            if (t >= 550) {
                y[0] += lh;
                Component msg = ClientAccount.hasAccount()
                        ? Component.translatable("boot.rhodesterminal.launch")
                        : Component.translatable("boot.rhodesterminal.register");
                g.drawString(font, msg, x, y[0], WHITE, false);
                y[0] += lh;
            }
        }

        // 光标
        if (blink()) g.fill(x, y[0] + 1, x + 6, y[0] + 9, 0xFFDDDDDD);

        // 右上角徽标
        String logo = "RHODES ISLAND";
        int lw = font.width(logo) + 12;
        int lx = width - lw - 10;
        com.rhodesterminal.client.render.Ui.outline(g, lx, 8, lw, 30, 0xFF9A9A9A);
        g.drawString(font, logo, lx + 6, 13, WHITE, false);
        g.drawString(font, "TERMINAL", lx + 6, 25, DIM, false);

        // 底部提示
        g.drawString(font, Component.translatable("boot.rhodesterminal.hint"), x, height - 14, DIM, false);

        // CRT 扫描线
        for (int sy = 0; sy < height; sy += 3) g.fill(0, sy, width, sy + 1, 0x30000000);
    }

    private boolean blink() {
        return (Util.getMillis() / 400) % 2 == 0;
    }

    private void line(GuiGraphics g, int x, int[] y, int lh, float at, String text, int color) {
        if (clock < at) return;
        // 逐字打出：每毫秒 0.12 个字符
        int chars = Math.min(text.length(), (int) ((clock - at) * 0.12f) + 1);
        g.drawString(font, text.substring(0, chars), x, y[0], color, false);
        y[0] += lh;
    }

    private void status(GuiGraphics g, int x, int[] y, int lh, int statusX, float at, String label, String status, int color) {
        if (clock < at) return;
        boolean done = clock >= at + 120;
        statusLine(g, x, y[0], statusX, label, done ? status : "", color);
        y[0] += lh;
    }

    private void statusLine(GuiGraphics g, int x, int y, int statusX, String label, String status, int color) {
        g.drawString(font, label + " ", x, y, GRAY, false);
        int dotsStart = x + font.width(label + " ");
        StringBuilder dots = new StringBuilder();
        while (dotsStart + font.width(dots + ".") < statusX - 4) dots.append('.');
        g.drawString(font, dots.toString(), dotsStart, y, DIM, false);
        if (!status.isEmpty()) g.drawString(font, status, statusX, y, color, false);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (super.keyPressed(keyCode, scanCode, modifiers)) return true; // ESC 关闭
        if (RhodesTerminalClient.OPEN_TERMINAL.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        fast = true;
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        fast = true;
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
