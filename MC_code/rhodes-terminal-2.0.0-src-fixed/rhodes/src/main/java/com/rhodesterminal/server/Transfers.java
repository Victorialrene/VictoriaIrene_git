package com.rhodesterminal.server;

import com.rhodesterminal.common.Limits;
import com.rhodesterminal.network.Packets.ImageChunk;
import com.rhodesterminal.network.Packets.UploadChunk;
import com.rhodesterminal.network.Packets.UploadResult;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** 图片上传的分片组装，以及图片下发的限速队列。所有方法都在服务端主线程调用。 */
public final class Transfers {
    private Transfers() {}

    private static final int MAX_PENDING_PER_PLAYER = 6;
    private static final long PENDING_TIMEOUT_MS = 90_000;

    private static final class Pending {
        final byte[] buf;
        final boolean[] got;
        int received;
        final int total;
        long touched = System.currentTimeMillis();

        Pending(int totalBytes, int total) {
            this.buf = new byte[totalBytes];
            this.got = new boolean[total];
            this.total = total;
        }
    }

    private static final Map<UUID, Map<Integer, Pending>> UPLOADS = new HashMap<>();
    private static final Map<UUID, ArrayDeque<Long>> UPLOAD_TIMES = new HashMap<>();

    private static final Map<UUID, ArrayDeque<ImageChunk>> SEND_QUEUE = new HashMap<>();
    private static final Map<UUID, Set<String>> SENDING = new HashMap<>();

    // ------------------------------------------------------------------ 上传

    public static void onUploadChunk(ServerPlayer player, UploadChunk c, CommunityStore store) {
        StoreConfig cfg = store.config();
        UUID id = player.getUUID();
        Map<Integer, Pending> mine = UPLOADS.computeIfAbsent(id, k -> new HashMap<>());
        Pending p = mine.get(c.uploadId());

        if (p == null) {
            int expectedChunks = (c.totalBytes() + Limits.CHUNK - 1) / Limits.CHUNK;
            if (c.totalBytes() <= 0 || c.totalBytes() > cfg.maxImageBytes) { fail(player, c.uploadId(), "too_big"); return; }
            if (c.total() != expectedChunks) { fail(player, c.uploadId(), "bad_data"); return; }
            if (mine.size() >= MAX_PENDING_PER_PLAYER) { fail(player, c.uploadId(), "busy"); return; }
            if (!allowUpload(id, cfg)) { fail(player, c.uploadId(), "rate_limited"); return; }
            p = new Pending(c.totalBytes(), c.total());
            mine.put(c.uploadId(), p);
        }

        if (c.total() != p.total || c.index() < 0 || c.index() >= p.total) { abort(player, c.uploadId(), "bad_data"); return; }
        int offset = c.index() * Limits.CHUNK;
        int expectedLen = Math.min(Limits.CHUNK, p.buf.length - offset);
        if (c.data().length != expectedLen) { abort(player, c.uploadId(), "bad_data"); return; }
        if (!p.got[c.index()]) {
            System.arraycopy(c.data(), 0, p.buf, offset, expectedLen);
            p.got[c.index()] = true;
            p.received++;
        }
        p.touched = System.currentTimeMillis();
        if (p.received < p.total) return;

        mine.remove(c.uploadId());
        String ext = Limits.imageExtension(p.buf);
        if (ext == null) { fail(player, c.uploadId(), "bad_format"); return; }
        String hash = Limits.sha1(p.buf);
        if (!store.saveImage(hash, ext, p.buf)) { fail(player, c.uploadId(), "server_error"); return; }
        PacketDistributor.sendToPlayer(player, new UploadResult(c.uploadId(), hash, ""));
    }

    private static boolean allowUpload(UUID id, StoreConfig cfg) {
        ArrayDeque<Long> times = UPLOAD_TIMES.computeIfAbsent(id, k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        while (!times.isEmpty() && now - times.peekFirst() > 600_000L) times.pollFirst();
        if (times.size() >= cfg.uploadsPer10Minutes) return false;
        times.addLast(now);
        return true;
    }

    private static void abort(ServerPlayer player, int uploadId, String error) {
        Map<Integer, Pending> mine = UPLOADS.get(player.getUUID());
        if (mine != null) mine.remove(uploadId);
        fail(player, uploadId, error);
    }

    private static void fail(ServerPlayer player, int uploadId, String error) {
        PacketDistributor.sendToPlayer(player, new UploadResult(uploadId, "", error));
    }

    // ------------------------------------------------------------------ 下发

    public static void requestImage(ServerPlayer player, String hash, CommunityStore store) {
        if (!Limits.isHash(hash)) return;
        UUID id = player.getUUID();
        Set<String> sending = SENDING.computeIfAbsent(id, k -> new HashSet<>());
        if (!sending.add(hash)) return; // 已经在发了

        Path file = store.imagePath(hash);
        if (file == null) {
            sending.remove(hash);
            PacketDistributor.sendToPlayer(player, new ImageChunk(hash, 0, 0, new byte[0]));
            return;
        }
        MinecraftServer server = player.server;
        CompletableFuture.supplyAsync(() -> {
            try {
                return Files.readAllBytes(file);
            } catch (Exception e) {
                return null;
            }
        }, Util.ioPool()).thenAccept(bytes -> server.execute(() -> {
            ServerPlayer still = server.getPlayerList().getPlayer(id);
            if (still == null) return;
            if (bytes == null || bytes.length == 0) {
                SENDING.getOrDefault(id, new HashSet<>()).remove(hash);
                PacketDistributor.sendToPlayer(still, new ImageChunk(hash, 0, 0, new byte[0]));
                return;
            }
            int total = (bytes.length + Limits.CHUNK - 1) / Limits.CHUNK;
            ArrayDeque<ImageChunk> q = SEND_QUEUE.computeIfAbsent(id, k -> new ArrayDeque<>());
            for (int i = 0; i < total; i++) {
                int from = i * Limits.CHUNK;
                q.add(new ImageChunk(hash, i, total, Arrays.copyOfRange(bytes, from, Math.min(bytes.length, from + Limits.CHUNK))));
            }
        }));
    }

    /** 每 tick 调用：按限速把排队的图片分片发出去，并清理超时的上传。 */
    public static void tick(MinecraftServer server, CommunityStore store) {
        int budget = store.config().downloadBytesPerTick;
        for (Iterator<Map.Entry<UUID, ArrayDeque<ImageChunk>>> it = SEND_QUEUE.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, ArrayDeque<ImageChunk>> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) { it.remove(); continue; }
            int sent = 0;
            ArrayDeque<ImageChunk> q = e.getValue();
            while (!q.isEmpty() && sent < budget) {
                ImageChunk c = q.pollFirst();
                PacketDistributor.sendToPlayer(player, c);
                sent += c.data().length;
                if (c.index() == c.total() - 1) {
                    Set<String> s = SENDING.get(e.getKey());
                    if (s != null) s.remove(c.hash());
                }
            }
            if (q.isEmpty()) it.remove();
        }

        if (server.getTickCount() % 100 == 0) {
            long now = System.currentTimeMillis();
            for (Map<Integer, Pending> m : UPLOADS.values()) m.values().removeIf(p -> now - p.touched > PENDING_TIMEOUT_MS);
            UPLOADS.values().removeIf(Map::isEmpty);
        }
    }

    public static void forget(UUID player) {
        UPLOADS.remove(player);
        SEND_QUEUE.remove(player);
        SENDING.remove(player);
    }

    public static void clearAll() {
        UPLOADS.clear();
        UPLOAD_TIMES.clear();
        SEND_QUEUE.clear();
        SENDING.clear();
    }
}
