package com.rhodesterminal.server;

import com.rhodesterminal.common.Limits;
import com.rhodesterminal.network.Packets.*;
import com.rhodesterminal.network.Views.CommentView;
import com.rhodesterminal.network.Views.PostView;
import com.rhodesterminal.server.Model.CommentData;
import com.rhodesterminal.server.Model.PostData;
import com.rhodesterminal.server.Model.ProfileData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.*;

/** 处理所有 C2S 包（在服务端主线程上执行）。 */
public final class ServerHandlers {
    private ServerHandlers() {}

    /** 玩家 → 正在查看的动态 id（详情页打开时，评论/点赞变化会推送给他）。 */
    private static final Map<UUID, String> VIEWING = new HashMap<>();
    private static final Map<UUID, Long> LAST_POST = new HashMap<>();
    private static final Map<UUID, Long> LAST_COMMENT = new HashMap<>();

    private static ServerPlayer player(IPayloadContext ctx) {
        return ctx.player() instanceof ServerPlayer sp ? sp : null;
    }

    private static void send(ServerPlayer p, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(p, payload);
    }

    private static void notice(ServerPlayer p, String key, boolean ok) {
        send(p, new Notice(key, ok));
    }

    public static boolean isAdmin(ServerPlayer p, CommunityStore store) {
        return p.hasPermissions(store.config().adminPermissionLevel);
    }

    // ------------------------------------------------------------------ 视图

    private static String displayName(CommunityStore store, String uuid) {
        try {
            ProfileData p = store.profile(UUID.fromString(uuid));
            if (p != null) return p.name;
        } catch (IllegalArgumentException ignored) {}
        return "?";
    }

    private static String avatarOf(CommunityStore store, String uuid) {
        try {
            ProfileData p = store.profile(UUID.fromString(uuid));
            if (p != null) return p.avatar;
        } catch (IllegalArgumentException ignored) {}
        return "";
    }

    private static UUID uuidOr(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return new UUID(0, 0);
        }
    }

    static PostView view(CommunityStore store, PostData p, ServerPlayer viewer, boolean admin) {
        String me = viewer.getUUID().toString();
        return new PostView(p.id, uuidOr(p.author), displayName(store, p.author), avatarOf(store, p.author),
                p.text, List.copyOf(p.images), store.config().showLocation ? p.location : "", p.createdAt,
                p.likes.size(), p.likes.contains(me), p.comments.size(), admin || p.author.equals(me));
    }

    static CommentView commentView(CommunityStore store, PostData post, CommentData c, ServerPlayer viewer, boolean admin) {
        String me = viewer.getUUID().toString();
        boolean del = admin || c.author.equals(me) || post.author.equals(me);
        return new CommentView(c.id, uuidOr(c.author), displayName(store, c.author), avatarOf(store, c.author),
                c.text, c.createdAt, del);
    }

    // ------------------------------------------------------------------ 同步

    public static void sendProfile(ServerPlayer p, CommunityStore store, int status) {
        ProfileData d = store.profile(p.getUUID());
        StoreConfig c = store.config();
        send(p, new Profile(d != null, p.getUUID(), d == null ? "" : d.name, d == null ? "" : d.avatar, status,
                c.maxImageBytes, c.maxImagesPerPost, c.maxPostChars, c.maxCommentChars));
    }

    public static void sendFeed(ServerPlayer p, CommunityStore store) {
        boolean admin = isAdmin(p, store);
        List<PostView> out = new ArrayList<>();
        for (PostData d : store.recentPosts(store.config().feedLimit)) out.add(view(store, d, p, admin));
        send(p, new Feed(out));
    }

    public static void broadcastFeed(MinecraftServer server, CommunityStore store) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) sendFeed(p, store);
    }

    private static void broadcastPostUpdate(MinecraftServer server, CommunityStore store, PostData post) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            send(p, new PostUpdate(view(store, post, p, isAdmin(p, store))));
        }
    }

    private static void sendDetail(ServerPlayer p, CommunityStore store, String postId) {
        PostData post = store.post(postId);
        if (post == null) {
            send(p, new PostDetail(postId, false, null, List.of()));
            return;
        }
        boolean admin = isAdmin(p, store);
        List<CommentView> cs = new ArrayList<>(post.comments.size());
        for (CommentData c : post.comments) cs.add(commentView(store, post, c, p, admin));
        send(p, new PostDetail(postId, true, view(store, post, p, admin), cs));
    }

    private static void pushDetailToViewers(MinecraftServer server, CommunityStore store, String postId) {
        for (Map.Entry<UUID, String> e : VIEWING.entrySet()) {
            if (!e.getValue().equals(postId)) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p != null) sendDetail(p, store, postId);
        }
    }

    public static void forget(UUID player) {
        VIEWING.remove(player);
        LAST_POST.remove(player);
        LAST_COMMENT.remove(player);
    }

    public static void clearAll() {
        VIEWING.clear();
        LAST_POST.clear();
        LAST_COMMENT.clear();
    }

    // ------------------------------------------------------------------ 处理器

    public static void hello(Hello p, IPayloadContext ctx) {
        ServerPlayer sp = player(ctx);
        CommunityStore store = CommunityStore.get();
        if (sp == null || store == null) return;
        sendProfile(sp, store, Profile.SYNC);
        sendFeed(sp, store);
    }

    public static void setProfile(SetProfile p, IPayloadContext ctx) {
        ServerPlayer sp = player(ctx);
        CommunityStore store = CommunityStore.get();
        if (sp == null || store == null) return;

        String name = p.name().strip();
        String avatar = p.avatar();
        if (!Limits.isValidName(name)) { sendProfile(sp, store, Profile.INVALID); return; }
        if (!avatar.isEmpty() && (!Limits.isHash(avatar) || !store.hasImage(avatar))) { sendProfile(sp, store, Profile.AVATAR_MISSING); return; }
        if (store.isNameTaken(name, sp.getUUID())) { sendProfile(sp, store, Profile.NAME_TAKEN); return; }

        ProfileData old = store.profile(sp.getUUID());
        ProfileData d = new ProfileData();
        d.name = name;
        d.avatar = avatar;
        d.createdAt = old != null ? old.createdAt : System.currentTimeMillis();
        d.mcName = sp.getGameProfile().getName();
        boolean changed = old == null || !old.name.equals(name) || !old.avatar.equals(avatar);
        store.putProfile(sp.getUUID(), d);
        sendProfile(sp, store, Profile.SAVED);
        if (changed) {
            // 名字/头像变了：所有人的列表里都要更新
            broadcastFeed(sp.server, store);
            for (Map.Entry<UUID, String> e : VIEWING.entrySet()) {
                ServerPlayer v = sp.server.getPlayerList().getPlayer(e.getKey());
                if (v != null) sendDetail(v, store, e.getValue());
            }
        }
    }

    public static void uploadChunk(UploadChunk p, IPayloadContext ctx) {
        ServerPlayer sp = player(ctx);
        CommunityStore store = CommunityStore.get();
        if (sp == null || store == null) return;
        Transfers.onUploadChunk(sp, p, store);
    }

    public static void createPost(CreatePost p, IPayloadContext ctx) {
        ServerPlayer sp = player(ctx);
        CommunityStore store = CommunityStore.get();
        if (sp == null || store == null) return;
        StoreConfig cfg = store.config();
        if (store.profile(sp.getUUID()) == null) { notice(sp, "no_profile", false); return; }

        long now = System.currentTimeMillis();
        Long last = LAST_POST.get(sp.getUUID());
        if (last != null && now - last < cfg.postCooldownSeconds * 1000L) { notice(sp, "cooldown", false); return; }

        String text = Limits.cleanText(p.text(), cfg.maxPostChars);
        List<String> imgs = new ArrayList<>();
        for (String h : p.images()) {
            if (!Limits.isHash(h) || !store.hasImage(h)) { notice(sp, "image_missing", false); return; }
            if (!imgs.contains(h)) imgs.add(h);
        }
        if (imgs.size() > cfg.maxImagesPerPost) { notice(sp, "too_many_images", false); return; }
        if (text.isEmpty() && imgs.isEmpty()) { notice(sp, "empty", false); return; }

        PostData d = new PostData();
        d.id = store.newId();
        d.author = sp.getUUID().toString();
        d.text = text;
        d.images = imgs;
        d.location = describeLocation(sp);
        d.createdAt = now;
        store.putPost(d);
        LAST_POST.put(sp.getUUID(), now);

        broadcastFeed(sp.server, store);
        notice(sp, "posted", true);
    }

    public static void addComment(AddComment p, IPayloadContext ctx) {
        ServerPlayer sp = player(ctx);
        CommunityStore store = CommunityStore.get();
        if (sp == null || store == null) return;
        StoreConfig cfg = store.config();
        if (store.profile(sp.getUUID()) == null) { notice(sp, "no_profile", false); return; }
        PostData post = store.post(p.postId());
        if (post == null) { notice(sp, "post_gone", false); return; }

        long now = System.currentTimeMillis();
        Long last = LAST_COMMENT.get(sp.getUUID());
        if (last != null && now - last < cfg.commentCooldownSeconds * 1000L) { notice(sp, "cooldown", false); return; }
        String text = Limits.cleanText(p.text(), cfg.maxCommentChars).replace('\n', ' ');
        if (text.isEmpty()) { notice(sp, "empty", false); return; }
        if (post.comments.size() >= cfg.maxCommentsPerPost) { notice(sp, "too_many_comments", false); return; }

        CommentData c = new CommentData();
        c.id = Long.toString(now, 36) + "-" + Integer.toString(post.comments.size(), 36);
        c.author = sp.getUUID().toString();
        c.text = text;
        c.createdAt = now;
        post.comments.add(c);
        store.savePost(post);
        LAST_COMMENT.put(sp.getUUID(), now);

        broadcastPostUpdate(sp.server, store, post);
        pushDetailToViewers(sp.server, store, post.id);
    }

    public static void toggleLike(ToggleLike p, IPayloadContext ctx) {
        ServerPlayer sp = player(ctx);
        CommunityStore store = CommunityStore.get();
        if (sp == null || store == null) return;
        if (store.profile(sp.getUUID()) == null) { notice(sp, "no_profile", false); return; }
        PostData post = store.post(p.postId());
        if (post == null) { notice(sp, "post_gone", false); return; }
        String me = sp.getUUID().toString();
        if (!post.likes.remove(me)) post.likes.add(me);
        store.savePost(post);
        broadcastPostUpdate(sp.server, store, post);
        pushDetailToViewers(sp.server, store, post.id);
    }

    public static void deletePost(DeletePost p, IPayloadContext ctx) {
        ServerPlayer sp = player(ctx);
        CommunityStore store = CommunityStore.get();
        if (sp == null || store == null) return;
        PostData post = store.post(p.postId());
        if (post == null) { sendDetail(sp, store, p.postId()); return; }
        if (!post.author.equals(sp.getUUID().toString()) && !isAdmin(sp, store)) { notice(sp, "no_permission", false); return; }
        store.removePost(post.id);
        broadcastFeed(sp.server, store);
        pushDetailToViewers(sp.server, store, post.id);
        notice(sp, "deleted", true);
    }

    public static void deleteComment(DeleteComment p, IPayloadContext ctx) {
        ServerPlayer sp = player(ctx);
        CommunityStore store = CommunityStore.get();
        if (sp == null || store == null) return;
        PostData post = store.post(p.postId());
        if (post == null) { notice(sp, "post_gone", false); return; }
        String me = sp.getUUID().toString();
        boolean admin = isAdmin(sp, store);
        boolean removed = post.comments.removeIf(c -> c.id.equals(p.commentId())
                && (admin || c.author.equals(me) || post.author.equals(me)));
        if (!removed) { notice(sp, "no_permission", false); return; }
        store.savePost(post);
        broadcastPostUpdate(sp.server, store, post);
        pushDetailToViewers(sp.server, store, post.id);
    }

    public static void openPost(OpenPost p, IPayloadContext ctx) {
        ServerPlayer sp = player(ctx);
        CommunityStore store = CommunityStore.get();
        if (sp == null || store == null) return;
        if (p.postId().isEmpty()) {
            VIEWING.remove(sp.getUUID());
            return;
        }
        VIEWING.put(sp.getUUID(), p.postId());
        sendDetail(sp, store, p.postId());
    }

    public static void imageRequest(ImageRequest p, IPayloadContext ctx) {
        ServerPlayer sp = player(ctx);
        CommunityStore store = CommunityStore.get();
        if (sp == null || store == null) return;
        Transfers.requestImage(sp, p.hash(), store);
    }

    // ------------------------------------------------------------------ 工具

    /** 例如 "Overworld (120, 64, -35)"；模组维度会显示成 "Modid: Name"。 */
    private static String describeLocation(ServerPlayer sp) {
        ResourceLocation dim = sp.level().dimension().location();
        String path = dim.getPath();
        StringBuilder name = new StringBuilder();
        for (String part : path.split("[_/]")) {
            if (part.isEmpty()) continue;
            if (!name.isEmpty()) name.append(' ');
            name.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        if (!dim.getNamespace().equals("minecraft")) name.insert(0, dim.getNamespace() + ": ");
        BlockPos pos = sp.blockPosition();
        return name + " (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";
    }
}
