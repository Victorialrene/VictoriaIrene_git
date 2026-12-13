package com.rhodesterminal.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * 淡灰色背景 + 透视的黑色线框网格，网格面按几层正弦波起伏并持续向镜头"流"过来，
 * 看起来像水面。所有线段画成细四边形（而不是 GL 线），在各平台上粗细一致。
 */
public final class FlowGrid {
    private FlowGrid() {}

    private static final int HALF_COLS = 40;     // 左右各 40 列
    private static final int ROWS = 36;          // 纵深 36 行
    private static final float SPACING = 1.0f;   // 世界坐标里的格距
    private static final float Z_NEAR = 0.6f;
    private static final float CAM_HEIGHT = 2.0f;
    private static final float FLOW_SPEED = 0.85f; // 每秒流过多少格
    private static final float LINE_WIDTH = 0.55f; // GUI 单位
    private static final float MAX_ALPHA = 0.42f;

    // 复用的投影缓存
    private static float[] sx = new float[0], sy = new float[0], sa = new float[0];

    /** 全局时间（秒），所有终端界面共用，切换界面时网格不会跳。 */
    public static float time() {
        return (Util.getMillis() % 3_600_000L) / 1000f;
    }

    public static float wave(float x, float z, float t) {
        return 0.26f * Mth.sin(x * 0.42f + t * 1.25f)
             + 0.22f * Mth.sin(z * 0.55f - t * 1.70f)
             + 0.14f * Mth.sin(x * 0.70f + z * 0.40f + t * 0.90f)
             + 0.08f * Mth.sin(x * 1.30f - z * 0.90f + t * 2.10f);
    }

    public static void render(GuiGraphics g, int width, int height, float t) {
        // 1) 淡灰底色（上浅下略深）
        g.fillGradient(0, 0, width, height, 0xFFEDEEEF, 0xFFC8CACD);
        g.flush(); // 先把底色画出去，否则它会在网格之后才被提交而盖住网格

        int cols = HALF_COLS * 2 + 1;
        int n = cols * ROWS;
        if (sx.length < n) { sx = new float[n]; sy = new float[n]; sa = new float[n]; }

        float horizon = height * 0.28f;
        float focal = height * 0.85f;
        float cx = width * 0.5f;
        float scroll = t * FLOW_SPEED;
        float offset = scroll % SPACING;
        float depth = ROWS * SPACING;

        for (int r = 0; r < ROWS; r++) {
            float zl = Z_NEAR + r * SPACING - offset;     // 相对镜头的深度
            float za = zl + scroll;                        // 绝对位置：波形跟着网格一起移动
            float farFade = Mth.clamp(1f - (zl - Z_NEAR) / depth, 0f, 1f);
            float nearFade = Mth.clamp((zl - Z_NEAR) / 1.2f, 0f, 1f);
            float fade = farFade * farFade * nearFade;
            float inv = focal / Math.max(zl, 0.05f);
            for (int c = 0; c < cols; c++) {
                float x = (c - HALF_COLS) * SPACING;
                float y = wave(x, za, t);
                int i = r * cols + c;
                sx[i] = cx + x * inv;
                sy[i] = horizon + (CAM_HEIGHT - y) * inv;
                // 波峰略深、波谷略浅，增加"水面反光"的层次
                float crest = 0.75f + 0.5f * Mth.clamp(y + 0.25f, 0f, 0.5f);
                sa[i] = MAX_ALPHA * fade * crest;
            }
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < cols; c++) {
                int i = r * cols + c;
                if (c + 1 < cols) segment(bb, m, i, i + 1, width, height);      // 横线
                if (r + 1 < ROWS) segment(bb, m, i, i + cols, width, height);   // 纵线
            }
        }

        MeshData mesh = bb.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void segment(BufferBuilder bb, Matrix4f m, int a, int b, int w, int h) {
        float ax = sx[a], ay = sy[a], bx = sx[b], by = sy[b];
        float alphaA = sa[a], alphaB = sa[b];
        if (alphaA < 0.01f && alphaB < 0.01f) return;
        // 两端都在屏幕同一侧外面就跳过
        if ((ax < 0 && bx < 0) || (ax > w && bx > w) || (ay < 0 && by < 0) || (ay > h && by > h)) return;

        float dx = bx - ax, dy = by - ay;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 0.001f) return;
        float hw = LINE_WIDTH * 0.5f;
        float nx = -dy / len * hw, ny = dx / len * hw;

        int ca = (int) (alphaA * 255f), cb = (int) (alphaB * 255f);
        bb.addVertex(m, ax + nx, ay + ny, 0).setColor(10, 10, 12, ca);
        bb.addVertex(m, bx + nx, by + ny, 0).setColor(10, 10, 12, cb);
        bb.addVertex(m, bx - nx, by - ny, 0).setColor(10, 10, 12, cb);
        bb.addVertex(m, ax - nx, ay - ny, 0).setColor(10, 10, 12, ca);
    }
}
