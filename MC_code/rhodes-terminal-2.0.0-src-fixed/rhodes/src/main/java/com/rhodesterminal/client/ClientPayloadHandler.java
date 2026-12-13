package com.rhodesterminal.client;

import com.rhodesterminal.client.image.RemoteImages;
import com.rhodesterminal.client.image.Uploader;
import com.rhodesterminal.network.Packets;
import net.minecraft.client.Minecraft;

/** 收到 S2C 包后更新缓存，并通知当前打开的终端界面。 */
public final class ClientPayloadHandler {
    private ClientPayloadHandler() {}

    /** 终端界面实现这个接口来接收事件，按需覆盖。 */
    public interface Listener {
        default void onProfileSync(Packets.Profile p) {}
        default void onFeedSync(int oldCount, int newCount) {}
        default void onPostUpdate(String postId) {}
        default void onDetailSync() {}
        default void onNotice(String key, boolean ok) {}
    }

    private static Listener listener() {
        return Minecraft.getInstance().screen instanceof Listener l ? l : null;
    }

    public static void onProfile(Packets.Profile p) {
        ClientState.applyProfile(p);
        Listener l = listener();
        if (l != null) l.onProfileSync(p);
    }

    public static void onFeed(Packets.Feed p) {
        int old = ClientState.feedLoaded() ? ClientState.feed().size() : -1;
        ClientState.applyFeed(p.posts());
        Listener l = listener();
        if (l != null) l.onFeedSync(old, p.posts().size());
    }

    public static void onPostUpdate(Packets.PostUpdate p) {
        ClientState.applyPostUpdate(p.post());
        Listener l = listener();
        if (l != null) l.onPostUpdate(p.post().id());
    }

    public static void onPostDetail(Packets.PostDetail p) {
        ClientState.applyDetail(p);
        Listener l = listener();
        if (l != null) l.onDetailSync();
    }

    public static void onUploadResult(Packets.UploadResult p) {
        Uploader.onResult(p);
    }

    public static void onImageChunk(Packets.ImageChunk p) {
        RemoteImages.onChunk(p);
    }

    public static void onNotice(Packets.Notice p) {
        Listener l = listener();
        if (l != null) l.onNotice(p.key(), p.ok());
    }
}
