package com.rhodesterminal.client;

import com.rhodesterminal.network.Packets;
import com.rhodesterminal.network.Views.CommentView;
import com.rhodesterminal.network.Views.PostView;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 客户端缓存：我的档案、服务端限制、动态列表、当前打开的详情。全部由服务端同步。 */
public final class ClientState {
    private ClientState() {}

    // ---- 档案
    private static boolean hasProfile;
    private static UUID self = new UUID(0, 0);
    private static String name = "";
    private static String avatar = "";
    private static int profileGen;

    // ---- 服务端限制（默认值只在收到同步前使用）
    public static int maxImageBytes = 3 * 1024 * 1024;
    public static int maxImages = 4;
    public static int maxPostChars = 800;
    public static int maxCommentChars = 200;

    // ---- 动态
    private static List<PostView> feed = new ArrayList<>();
    private static boolean feedLoaded;
    private static int feedGen;

    // ---- 详情
    private static String detailId = "";
    private static boolean detailExists;
    private static PostView detailPost;
    private static List<CommentView> detailComments = List.of();
    private static int detailGen;

    static void applyProfile(Packets.Profile p) {
        hasProfile = p.has();
        self = p.self();
        name = p.name();
        avatar = p.avatar();
        maxImageBytes = p.maxImageBytes();
        maxImages = p.maxImages();
        maxPostChars = p.maxPostChars();
        maxCommentChars = p.maxCommentChars();
        profileGen++;
    }

    static void applyFeed(List<PostView> posts) {
        feed = new ArrayList<>(posts);
        feedLoaded = true;
        feedGen++;
    }

    static void applyPostUpdate(PostView p) {
        for (int i = 0; i < feed.size(); i++) {
            if (feed.get(i).id().equals(p.id())) {
                feed.set(i, p);
                break;
            }
        }
        if (detailPost != null && detailPost.id().equals(p.id())) detailPost = p;
        feedGen++;
    }

    static void applyDetail(Packets.PostDetail d) {
        if (!d.postId().equals(detailId)) return;
        detailExists = d.exists();
        detailPost = d.post();
        detailComments = List.copyOf(d.comments());
        detailGen++;
    }

    /** 本地先改点赞状态（乐观更新），服务端的 PostUpdate 随后会校正。 */
    public static void localToggleLike(String postId) {
        for (int i = 0; i < feed.size(); i++) {
            PostView p = feed.get(i);
            if (p.id().equals(postId)) {
                feed.set(i, p.withLike(!p.liked()));
                break;
            }
        }
        if (detailPost != null && detailPost.id().equals(postId)) detailPost = detailPost.withLike(!detailPost.liked());
        feedGen++;
    }

    public static void beginDetail(String postId) {
        detailId = postId;
        detailExists = true;
        detailComments = List.of();
        detailPost = null;
        for (PostView p : feed) if (p.id().equals(postId)) detailPost = p;
        detailGen++;
    }

    static void reset() {
        hasProfile = false;
        self = new UUID(0, 0);
        name = "";
        avatar = "";
        profileGen = 0;
        feed = new ArrayList<>();
        feedLoaded = false;
        feedGen = 0;
        detailId = "";
        detailPost = null;
        detailComments = List.of();
        detailGen = 0;
    }

    public static boolean hasProfile() { return hasProfile; }
    public static UUID self() { return self; }
    public static String name() { return name; }
    public static String avatar() { return avatar; }
    public static int profileGen() { return profileGen; }

    public static List<PostView> feed() { return feed; }
    public static boolean feedLoaded() { return feedLoaded; }
    public static int feedGen() { return feedGen; }

    public static String detailId() { return detailId; }
    public static boolean detailExists() { return detailExists; }
    public static PostView detailPost() { return detailPost; }
    public static List<CommentView> detailComments() { return detailComments; }
    public static int detailGen() { return detailGen; }
}
