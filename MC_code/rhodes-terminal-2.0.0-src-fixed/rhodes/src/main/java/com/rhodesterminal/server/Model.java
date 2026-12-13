package com.rhodesterminal.server;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 存进 JSON 文件的数据结构。UUID 一律存成字符串，方便服主直接打开文件查看/修改。 */
public final class Model {
    private Model() {}

    public static final class ProfileData {
        public String name = "";
        /** 头像图片哈希（images/ 目录下的文件名，不含扩展名）；空串 = 默认头像。 */
        public String avatar = "";
        public long createdAt;
        /** 玩家的 Minecraft 用户名，仅供服主辨认。 */
        public String mcName = "";
    }

    public static final class CommentData {
        public String id = "";
        public String author = "";
        public String text = "";
        public long createdAt;
    }

    public static final class PostData {
        public String id = "";
        public String author = "";
        public String text = "";
        public List<String> images = new ArrayList<>();
        public String location = "";
        public long createdAt;
        public Set<String> likes = new LinkedHashSet<>();
        public List<CommentData> comments = new ArrayList<>();

        void normalize() {
            if (text == null) text = "";
            if (images == null) images = new ArrayList<>();
            if (location == null) location = "";
            if (likes == null) likes = new LinkedHashSet<>();
            if (comments == null) comments = new ArrayList<>();
            comments.removeIf(c -> c == null || c.id == null || c.author == null);
            for (CommentData c : comments) if (c.text == null) c.text = "";
        }
    }
}
