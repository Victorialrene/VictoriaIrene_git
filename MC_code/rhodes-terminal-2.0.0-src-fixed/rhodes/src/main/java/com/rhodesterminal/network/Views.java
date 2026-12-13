package com.rhodesterminal.network;

import com.rhodesterminal.common.Limits;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 网络上传输的只读视图（作者名字/头像在发送时由服务端填入最新值，所以改名会立刻反映到旧动态上）。 */
public final class Views {
    private Views() {}

    public record PostView(String id, UUID author, String authorName, String authorAvatar, String text,
                           List<String> images, String location, long createdAt,
                           int likes, boolean liked, int comments, boolean canDelete) {

        public void write(FriendlyByteBuf buf) {
            buf.writeUtf(id, 64);
            buf.writeUUID(author);
            buf.writeUtf(authorName, 64);
            buf.writeUtf(authorAvatar, 64);
            buf.writeUtf(text, Limits.MAX_STR);
            buf.writeVarInt(images.size());
            for (String h : images) buf.writeUtf(h, 64);
            buf.writeUtf(location, 128);
            buf.writeLong(createdAt);
            buf.writeVarInt(likes);
            buf.writeBoolean(liked);
            buf.writeVarInt(comments);
            buf.writeBoolean(canDelete);
        }

        public static PostView read(FriendlyByteBuf buf) {
            String id = buf.readUtf(64);
            UUID author = buf.readUUID();
            String name = buf.readUtf(64);
            String avatar = buf.readUtf(64);
            String text = buf.readUtf(Limits.MAX_STR);
            int n = Math.min(buf.readVarInt(), Limits.HARD_MAX_IMAGES);
            List<String> imgs = new ArrayList<>(n);
            for (int i = 0; i < n; i++) imgs.add(buf.readUtf(64));
            String loc = buf.readUtf(128);
            long at = buf.readLong();
            int likes = buf.readVarInt();
            boolean liked = buf.readBoolean();
            int comments = buf.readVarInt();
            boolean del = buf.readBoolean();
            return new PostView(id, author, name, avatar, text, List.copyOf(imgs), loc, at, likes, liked, comments, del);
        }

        public PostView withLike(boolean nowLiked) {
            int l = Math.max(0, likes + (nowLiked == liked ? 0 : nowLiked ? 1 : -1));
            return new PostView(id, author, authorName, authorAvatar, text, images, location, createdAt, l, nowLiked, comments, canDelete);
        }
    }

    public record CommentView(String id, UUID author, String authorName, String authorAvatar, String text,
                              long createdAt, boolean canDelete) {
        public void write(FriendlyByteBuf buf) {
            buf.writeUtf(id, 64);
            buf.writeUUID(author);
            buf.writeUtf(authorName, 64);
            buf.writeUtf(authorAvatar, 64);
            buf.writeUtf(text, Limits.MAX_STR);
            buf.writeLong(createdAt);
            buf.writeBoolean(canDelete);
        }

        public static CommentView read(FriendlyByteBuf buf) {
            return new CommentView(buf.readUtf(64), buf.readUUID(), buf.readUtf(64), buf.readUtf(64),
                    buf.readUtf(Limits.MAX_STR), buf.readLong(), buf.readBoolean());
        }
    }
}
