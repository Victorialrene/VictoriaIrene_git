package com.rhodesterminal.client.image;

import com.mojang.blaze3d.platform.NativeImage;
import com.rhodesterminal.RhodesTerminal;
import com.rhodesterminal.common.Limits;
import com.rhodesterminal.network.Packets;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 按哈希获取服务端图片：先查本地缓存（.minecraft/rhodesterminal_cache/），没有再向服务端分片下载。
 * 解码在后台线程，生成纹理在渲染线程。每张图生成两张纹理：正文图（长边≤1024）和圆形头像（128）。
 */
public final class RemoteImages {
    private RemoteImages() {}

    public static final int REQUESTED = 0, DECODING = 1, READY = 2, FAILED = 3;
    private static final int MAX_TEX = 1024, AVATAR_TEX = 128;
    private static final long RETRY_MS = 15_000, TIMEOUT_MS = 45_000;

    public static final class Img {
        public final String hash;
        volatile int state = REQUESTED;
        public ResourceLocation tex, avatarTex;
        public int width, height;
        byte[][] parts;
        int received;
        long since;

        Img(String hash) { this.hash = hash; }

        public boolean ready() { return state == READY; }
        public boolean failed() { return state == FAILED; }
        public float aspect() { return width <= 0 ? 0.75f : height / (float) width; }
    }

    private record Decoded(int w, int h, int[] main, int[] avatar) {}

    private static final Map<String, Img> CACHE = new HashMap<>();
    private static int generation;

    private static Path cacheDir() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("rhodesterminal_cache");
    }

    /** 每次有图片加载完成就 +1，界面可以据此重新排版。 */
    public static int generation() {
        return generation;
    }

    /** 只查看缓存，不触发加载。 */
    public static Img peek(String hash) {
        return CACHE.get(hash);
    }

    /** 获取图片（不存在就开始加载）。哈希不合法返回 null。 */
    public static Img get(String hash) {
        if (!Limits.isHash(hash)) return null;
        Img img = CACHE.get(hash);
        if (img == null) {
            img = new Img(hash);
            CACHE.put(hash, img);
            load(img);
        } else if (img.state == FAILED && Util.getMillis() - img.since > RETRY_MS) {
            load(img);
        }
        return img;
    }

    private static void load(Img img) {
        img.state = REQUESTED;
        img.since = Util.getMillis();
        img.parts = null;
        img.received = 0;
        Path file = cacheDir().resolve(img.hash);
        Minecraft mc = Minecraft.getInstance();
        CompletableFuture.supplyAsync(() -> {
            try {
                if (!Files.exists(file)) return null;
                byte[] b = Files.readAllBytes(file);
                return Limits.sha1(b).equals(img.hash) ? b : null;
            } catch (Exception e) {
                return null;
            }
        }, Util.ioPool()).thenAcceptAsync(bytes -> {
            if (CACHE.get(img.hash) != img) return;
            if (bytes != null) {
                decode(img, bytes);
            } else if (mc.getConnection() != null) {
                img.since = Util.getMillis();
                PacketDistributor.sendToServer(new Packets.ImageRequest(img.hash));
            } else {
                fail(img);
            }
        }, mc);
    }

    /** 本地刚选好的图片：直接放进缓存，发布后不必再下载一遍。 */
    public static void putLocal(String hash, byte[] bytes) {
        Img img = CACHE.computeIfAbsent(hash, Img::new);
        if (img.state == READY || img.state == DECODING) return;
        writeDisk(hash, bytes);
        decode(img, bytes);
    }

    public static void onChunk(Packets.ImageChunk c) {
        Img img = CACHE.get(c.hash());
        if (img == null || img.state != REQUESTED) return;
        if (c.total() <= 0 || c.total() > Limits.HARD_MAX_CHUNKS) { fail(img); return; }
        if (img.parts == null || img.parts.length != c.total()) {
            img.parts = new byte[c.total()][];
            img.received = 0;
        }
        if (c.index() < 0 || c.index() >= c.total()) return;
        if (img.parts[c.index()] == null) {
            img.parts[c.index()] = c.data();
            img.received++;
        }
        img.since = Util.getMillis();
        if (img.received < c.total()) return;

        int len = 0;
        for (byte[] p : img.parts) len += p.length;
        byte[] all = new byte[len];
        int off = 0;
        for (byte[] p : img.parts) {
            System.arraycopy(p, 0, all, off, p.length);
            off += p.length;
        }
        img.parts = null;
        if (!Limits.sha1(all).equals(img.hash)) { fail(img); return; }
        writeDisk(img.hash, all);
        decode(img, all);
    }

    private static void writeDisk(String hash, byte[] bytes) {
        Path dir = cacheDir();
        Util.ioPool().execute(() -> {
            try {
                Files.createDirectories(dir);
                Path f = dir.resolve(hash);
                if (!Files.exists(f)) Files.write(f, bytes);
            } catch (Exception e) {
                RhodesTerminal.LOGGER.debug("[RhodesTerminal] cache write failed: {}", e.toString());
            }
        });
    }

    private static void decode(Img img, byte[] bytes) {
        img.state = DECODING;
        Minecraft mc = Minecraft.getInstance();
        CompletableFuture.supplyAsync(() -> {
            try {
                BufferedImage src = ImageOps.decode(bytes);
                BufferedImage main = ImageOps.fit(src, MAX_TEX, true);
                BufferedImage av = ImageOps.squareExact(src, AVATAR_TEX, true);
                int[] avPx = ImageOps.argb(av);
                ImageOps.circleMask(avPx, av.getWidth());
                return new Decoded(main.getWidth(), main.getHeight(), ImageOps.argb(main), avPx);
            } catch (Throwable t) {
                RhodesTerminal.LOGGER.warn("[RhodesTerminal] cannot decode image {}: {}", img.hash, t.toString());
                return null;
            }
        }, Util.backgroundExecutor()).thenAcceptAsync(d -> {
            if (CACHE.get(img.hash) != img) return;
            if (d == null) { fail(img); return; }
            int avSize = (int) Math.round(Math.sqrt(d.avatar().length));
            img.tex = upload("img/" + img.hash, d.main(), d.w(), d.h());
            img.avatarTex = upload("avatar/" + img.hash, d.avatar(), avSize, avSize);
            img.width = d.w();
            img.height = d.h();
            img.state = READY;
            generation++;
        }, mc);
    }

    private static ResourceLocation upload(String path, int[] argb, int w, int h) {
        NativeImage ni = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = argb[y * w + x];
                // NativeImage 内部是 ABGR
                ni.setPixelRGBA(x, y, (c & 0xFF00FF00) | ((c >> 16) & 0xFF) | ((c & 0xFF) << 16));
            }
        }
        DynamicTexture t = new DynamicTexture(ni);
        t.setFilter(true, false);
        ResourceLocation loc = RhodesTerminal.id(path);
        Minecraft.getInstance().getTextureManager().register(loc, t);
        return loc;
    }

    private static void fail(Img img) {
        img.state = FAILED;
        img.parts = null;
        img.since = Util.getMillis();
        generation++;
    }

    /** 客户端每 tick 调用：清理超时的下载。 */
    public static void tick() {
        long now = Util.getMillis();
        for (Img img : CACHE.values()) {
            if (img.state == REQUESTED && now - img.since > TIMEOUT_MS) fail(img);
        }
    }

    /** 退出世界时释放所有纹理。 */
    public static void clear() {
        Minecraft mc = Minecraft.getInstance();
        for (Img img : CACHE.values()) {
            if (img.tex != null) mc.getTextureManager().release(img.tex);
            if (img.avatarTex != null) mc.getTextureManager().release(img.avatarTex);
        }
        CACHE.clear();
        generation++;
    }
}
