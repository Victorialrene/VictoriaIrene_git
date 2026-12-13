package com.rhodesterminal.client.image;

import com.rhodesterminal.common.Limits;
import com.rhodesterminal.network.Packets;
import net.minecraft.Util;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;
import java.util.function.Consumer;

/** 把图片分片上传给服务端。每 tick 发送少量分片，避免一次塞满网络。 */
public final class Uploader {
    private Uploader() {}

    /** 上传结果：成功时 hash 非空；失败时 error 是翻译键后缀。 */
    public record Result(String hash, String error) {
        public boolean ok() { return !hash.isEmpty(); }
    }

    private static final int CHUNKS_PER_TICK = 6;
    private static final long TIMEOUT_MS = 60_000;

    private static final class Job {
        final int id;
        final byte[] data;
        final int total;
        int next;
        long lastActivity = Util.getMillis();
        final Consumer<Result> callback;
        /** 0..1 上传进度 */
        float progress() { return total == 0 ? 1f : next / (float) total; }

        Job(int id, byte[] data, Consumer<Result> cb) {
            this.id = id;
            this.data = data;
            this.total = (data.length + Limits.CHUNK - 1) / Limits.CHUNK;
            this.callback = cb;
        }
    }

    private static int nextId = new Random().nextInt(1 << 20);
    private static final Map<Integer, Job> JOBS = new LinkedHashMap<>();

    /** 开始上传，返回上传编号。callback 在主线程调用。 */
    public static int upload(byte[] data, Consumer<Result> callback) {
        int id = ++nextId;
        JOBS.put(id, new Job(id, data, callback));
        return id;
    }

    /** 某个上传的进度（0..1），不存在时返回 1。 */
    public static float progress(int id) {
        Job j = JOBS.get(id);
        return j == null ? 1f : j.progress();
    }

    public static void tick() {
        int budget = CHUNKS_PER_TICK;
        long now = Util.getMillis();
        for (Iterator<Job> it = JOBS.values().iterator(); it.hasNext(); ) {
            Job j = it.next();
            if (now - j.lastActivity > TIMEOUT_MS) {
                it.remove();
                j.callback.accept(new Result("", "timeout"));
                continue;
            }
            while (budget > 0 && j.next < j.total) {
                int from = j.next * Limits.CHUNK;
                byte[] part = Arrays.copyOfRange(j.data, from, Math.min(j.data.length, from + Limits.CHUNK));
                PacketDistributor.sendToServer(new Packets.UploadChunk(j.id, j.next, j.total, j.data.length, part));
                j.next++;
                j.lastActivity = now;
                budget--;
            }
            if (budget <= 0) break;
        }
    }

    public static void onResult(Packets.UploadResult r) {
        Job j = JOBS.remove(r.uploadId());
        if (j != null) j.callback.accept(new Result(r.hash(), r.error()));
    }

    public static void clear() {
        JOBS.clear();
    }
}
