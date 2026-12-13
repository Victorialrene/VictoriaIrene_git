package com.rhodesterminal.network;

import com.rhodesterminal.RhodesTerminal;
import com.rhodesterminal.common.Limits;
import com.rhodesterminal.network.Views.CommentView;
import com.rhodesterminal.network.Views.PostView;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 所有网络包。C2S = 客户端发给服务端，S2C = 服务端发给客户端。
 * 每个包都是一个 record：write(buf) 负责编码，(FriendlyByteBuf) 构造器负责解码。
 */
public final class Packets {
    private Packets() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> typeOf(String name) {
        return new CustomPacketPayload.Type<>(RhodesTerminal.id(name));
    }

    // ===================================================================== C2S

    /** 打开终端/手动刷新：请求档案 + 动态列表。 */
    public record Hello() implements CustomPacketPayload {
        public static final Hello INSTANCE = new Hello();
        public static final Type<Hello> TYPE = typeOf("hello");
        public static final StreamCodec<FriendlyByteBuf, Hello> CODEC = StreamCodec.unit(INSTANCE);
        @Override public Type<Hello> type() { return TYPE; }
    }

    /** 注册或修改档案。avatar 为空串 = 默认头像，否则是已上传图片的哈希。 */
    public record SetProfile(String name, String avatar) implements CustomPacketPayload {
        public static final Type<SetProfile> TYPE = typeOf("set_profile");
        public static final StreamCodec<FriendlyByteBuf, SetProfile> CODEC = CustomPacketPayload.codec(SetProfile::write, SetProfile::read);
        static SetProfile read(FriendlyByteBuf b) { return new SetProfile(b.readUtf(64), b.readUtf(64)); }
        void write(FriendlyByteBuf b) { b.writeUtf(name, 64); b.writeUtf(avatar, 64); }
        @Override public Type<SetProfile> type() { return TYPE; }
    }

    /** 图片上传分片。uploadId 由客户端生成，服务端收齐后回复 UploadResult。 */
    public record UploadChunk(int uploadId, int index, int total, int totalBytes, byte[] data) implements CustomPacketPayload {
        public static final Type<UploadChunk> TYPE = typeOf("upload_chunk");
        public static final StreamCodec<FriendlyByteBuf, UploadChunk> CODEC = CustomPacketPayload.codec(UploadChunk::write, UploadChunk::read);
        static UploadChunk read(FriendlyByteBuf b) { return new UploadChunk(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readByteArray(Limits.CHUNK)); }
        void write(FriendlyByteBuf b) { b.writeVarInt(uploadId); b.writeVarInt(index); b.writeVarInt(total); b.writeVarInt(totalBytes); b.writeByteArray(data); }
        @Override public Type<UploadChunk> type() { return TYPE; }
    }

    public record CreatePost(String text, List<String> images) implements CustomPacketPayload {
        public static final Type<CreatePost> TYPE = typeOf("create_post");
        public static final StreamCodec<FriendlyByteBuf, CreatePost> CODEC = CustomPacketPayload.codec(CreatePost::write, CreatePost::read);
        static CreatePost read(FriendlyByteBuf b) { return new CreatePost(b.readUtf(Limits.MAX_STR), readHashes(b)); }
        void write(FriendlyByteBuf b) { b.writeUtf(text, Limits.MAX_STR); writeHashes(b, images); }
        @Override public Type<CreatePost> type() { return TYPE; }
    }

    public record AddComment(String postId, String text) implements CustomPacketPayload {
        public static final Type<AddComment> TYPE = typeOf("add_comment");
        public static final StreamCodec<FriendlyByteBuf, AddComment> CODEC = CustomPacketPayload.codec(AddComment::write, AddComment::read);
        static AddComment read(FriendlyByteBuf b) { return new AddComment(b.readUtf(64), b.readUtf(Limits.MAX_STR)); }
        void write(FriendlyByteBuf b) { b.writeUtf(postId, 64); b.writeUtf(text, Limits.MAX_STR); }
        @Override public Type<AddComment> type() { return TYPE; }
    }

    public record ToggleLike(String postId) implements CustomPacketPayload {
        public static final Type<ToggleLike> TYPE = typeOf("toggle_like");
        public static final StreamCodec<FriendlyByteBuf, ToggleLike> CODEC = CustomPacketPayload.codec(ToggleLike::write, ToggleLike::read);
        static ToggleLike read(FriendlyByteBuf b) { return new ToggleLike(b.readUtf(64)); }
        void write(FriendlyByteBuf b) { b.writeUtf(postId, 64); }
        @Override public Type<ToggleLike> type() { return TYPE; }
    }

    public record DeletePost(String postId) implements CustomPacketPayload {
        public static final Type<DeletePost> TYPE = typeOf("delete_post");
        public static final StreamCodec<FriendlyByteBuf, DeletePost> CODEC = CustomPacketPayload.codec(DeletePost::write, DeletePost::read);
        static DeletePost read(FriendlyByteBuf b) { return new DeletePost(b.readUtf(64)); }
        void write(FriendlyByteBuf b) { b.writeUtf(postId, 64); }
        @Override public Type<DeletePost> type() { return TYPE; }
    }

    public record DeleteComment(String postId, String commentId) implements CustomPacketPayload {
        public static final Type<DeleteComment> TYPE = typeOf("delete_comment");
        public static final StreamCodec<FriendlyByteBuf, DeleteComment> CODEC = CustomPacketPayload.codec(DeleteComment::write, DeleteComment::read);
        static DeleteComment read(FriendlyByteBuf b) { return new DeleteComment(b.readUtf(64), b.readUtf(64)); }
        void write(FriendlyByteBuf b) { b.writeUtf(postId, 64); b.writeUtf(commentId, 64); }
        @Override public Type<DeleteComment> type() { return TYPE; }
    }

    /** 打开某条动态的详情（会收到评论，并在有新评论时持续推送）；postId 为空串表示关闭。 */
    public record OpenPost(String postId) implements CustomPacketPayload {
        public static final Type<OpenPost> TYPE = typeOf("open_post");
        public static final StreamCodec<FriendlyByteBuf, OpenPost> CODEC = CustomPacketPayload.codec(OpenPost::write, OpenPost::read);
        static OpenPost read(FriendlyByteBuf b) { return new OpenPost(b.readUtf(64)); }
        void write(FriendlyByteBuf b) { b.writeUtf(postId, 64); }
        @Override public Type<OpenPost> type() { return TYPE; }
    }

    public record ImageRequest(String hash) implements CustomPacketPayload {
        public static final Type<ImageRequest> TYPE = typeOf("image_request");
        public static final StreamCodec<FriendlyByteBuf, ImageRequest> CODEC = CustomPacketPayload.codec(ImageRequest::write, ImageRequest::read);
        static ImageRequest read(FriendlyByteBuf b) { return new ImageRequest(b.readUtf(64)); }
        void write(FriendlyByteBuf b) { b.writeUtf(hash, 64); }
        @Override public Type<ImageRequest> type() { return TYPE; }
    }

    // ===================================================================== S2C

    /** 档案同步，顺带把服务端的各项限制告诉客户端。 */
    public record Profile(boolean has, UUID self, String name, String avatar, int status,
                          int maxImageBytes, int maxImages, int maxPostChars, int maxCommentChars) implements CustomPacketPayload {
        public static final int SYNC = 0, SAVED = 1, NAME_TAKEN = 2, INVALID = 3, AVATAR_MISSING = 4;
        public static final Type<Profile> TYPE = typeOf("profile");
        public static final StreamCodec<FriendlyByteBuf, Profile> CODEC = CustomPacketPayload.codec(Profile::write, Profile::read);
        static Profile read(FriendlyByteBuf b) { return new Profile(b.readBoolean(), b.readUUID(), b.readUtf(64), b.readUtf(64), b.readVarInt(),
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()); }
        void write(FriendlyByteBuf b) {
            b.writeBoolean(has); b.writeUUID(self); b.writeUtf(name, 64); b.writeUtf(avatar, 64); b.writeVarInt(status);
            b.writeVarInt(maxImageBytes); b.writeVarInt(maxImages); b.writeVarInt(maxPostChars); b.writeVarInt(maxCommentChars);
        }
        @Override public Type<Profile> type() { return TYPE; }
    }

    /** 完整的动态列表（不含评论正文），按时间从新到旧。 */
    public record Feed(List<PostView> posts) implements CustomPacketPayload {
        public static final Type<Feed> TYPE = typeOf("feed");
        public static final StreamCodec<FriendlyByteBuf, Feed> CODEC = CustomPacketPayload.codec(Feed::write, Feed::read);
        static Feed read(FriendlyByteBuf b) { return new Feed(readPosts(b)); }
        void write(FriendlyByteBuf b) { b.writeVarInt(posts.size()); for (PostView p : posts) p.write(b); }
        @Override public Type<Feed> type() { return TYPE; }
        private static List<PostView> readPosts(FriendlyByteBuf b) {
            int n = b.readVarInt();
            if (n < 0 || n > 10000) throw new IllegalArgumentException("bad feed size " + n);
            List<PostView> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) out.add(PostView.read(b));
            return out;
        }
    }

    /** 单条动态的计数变化（点赞、评论数）。 */
    public record PostUpdate(PostView post) implements CustomPacketPayload {
        public static final Type<PostUpdate> TYPE = typeOf("post_update");
        public static final StreamCodec<FriendlyByteBuf, PostUpdate> CODEC = CustomPacketPayload.codec(PostUpdate::write, PostUpdate::read);
        static PostUpdate read(FriendlyByteBuf b) { return new PostUpdate(PostView.read(b)); }
        void write(FriendlyByteBuf b) { post.write(b); }
        @Override public Type<PostUpdate> type() { return TYPE; }
    }

    /** 详情：动态 + 全部评论（从旧到新）。exists=false 表示动态已被删除。 */
    public record PostDetail(String postId, boolean exists, PostView post, List<CommentView> comments) implements CustomPacketPayload {
        public static final Type<PostDetail> TYPE = typeOf("post_detail");
        public static final StreamCodec<FriendlyByteBuf, PostDetail> CODEC = CustomPacketPayload.codec(PostDetail::write, PostDetail::read);
        static PostDetail read(FriendlyByteBuf b) {
            String id = b.readUtf(64);
            if (!b.readBoolean()) return new PostDetail(id, false, null, List.of());
            PostView p = PostView.read(b);
            int n = b.readVarInt();
            if (n < 0 || n > 100000) throw new IllegalArgumentException("bad comment count " + n);
            List<CommentView> cs = new ArrayList<>(n);
            for (int i = 0; i < n; i++) cs.add(CommentView.read(b));
            return new PostDetail(id, true, p, cs);
        }
        void write(FriendlyByteBuf b) {
            b.writeUtf(postId, 64);
            b.writeBoolean(exists && post != null);
            if (exists && post != null) {
                post.write(b);
                b.writeVarInt(comments.size());
                for (CommentView c : comments) c.write(b);
            }
        }
        @Override public Type<PostDetail> type() { return TYPE; }
    }

    /** 上传结果：hash 为空表示失败，error 是翻译键后缀。 */
    public record UploadResult(int uploadId, String hash, String error) implements CustomPacketPayload {
        public static final Type<UploadResult> TYPE = typeOf("upload_result");
        public static final StreamCodec<FriendlyByteBuf, UploadResult> CODEC = CustomPacketPayload.codec(UploadResult::write, UploadResult::read);
        static UploadResult read(FriendlyByteBuf b) { return new UploadResult(b.readVarInt(), b.readUtf(64), b.readUtf(64)); }
        void write(FriendlyByteBuf b) { b.writeVarInt(uploadId); b.writeUtf(hash, 64); b.writeUtf(error, 64); }
        @Override public Type<UploadResult> type() { return TYPE; }
    }

    /** 图片下载分片。total=0 表示服务端没有这张图。 */
    public record ImageChunk(String hash, int index, int total, byte[] data) implements CustomPacketPayload {
        public static final Type<ImageChunk> TYPE = typeOf("image_chunk");
        public static final StreamCodec<FriendlyByteBuf, ImageChunk> CODEC = CustomPacketPayload.codec(ImageChunk::write, ImageChunk::read);
        static ImageChunk read(FriendlyByteBuf b) { return new ImageChunk(b.readUtf(64), b.readVarInt(), b.readVarInt(), b.readByteArray(Limits.CHUNK)); }
        void write(FriendlyByteBuf b) { b.writeUtf(hash, 64); b.writeVarInt(index); b.writeVarInt(total); b.writeByteArray(data); }
        @Override public Type<ImageChunk> type() { return TYPE; }
    }

    /** 操作结果提示。key 是翻译键后缀（notice.rhodesterminal.<key>），ok 决定颜色。 */
    public record Notice(String key, boolean ok) implements CustomPacketPayload {
        public static final Type<Notice> TYPE = typeOf("notice");
        public static final StreamCodec<FriendlyByteBuf, Notice> CODEC = CustomPacketPayload.codec(Notice::write, Notice::read);
        static Notice read(FriendlyByteBuf b) { return new Notice(b.readUtf(64), b.readBoolean()); }
        void write(FriendlyByteBuf b) { b.writeUtf(key, 64); b.writeBoolean(ok); }
        @Override public Type<Notice> type() { return TYPE; }
    }

    // ===================================================================== helpers

    static List<String> readHashes(FriendlyByteBuf b) {
        int n = b.readVarInt();
        if (n < 0 || n > Limits.HARD_MAX_IMAGES) throw new IllegalArgumentException("too many images");
        List<String> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(b.readUtf(64));
        return out;
    }

    static void writeHashes(FriendlyByteBuf b, List<String> hashes) {
        b.writeVarInt(hashes.size());
        for (String h : hashes) b.writeUtf(h, 64);
    }
}
