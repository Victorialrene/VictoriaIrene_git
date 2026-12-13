package com.rhodesterminal.server;

/**
 * 服务端配置，对应 <存档>/rhodesterminal/config.json。
 * 改完后执行 /rhodesterminal reload 即可生效（或重启服务端）。
 */
public final class StoreConfig {
    /** 单张图片最大字节数（客户端会先压缩到这个大小以内再上传）。 */
    public int maxImageBytes = 3 * 1024 * 1024;
    /** 每条动态最多几张图。 */
    public int maxImagesPerPost = 4;
    /** 动态正文最多多少字。 */
    public int maxPostChars = 800;
    /** 评论最多多少字。 */
    public int maxCommentChars = 200;
    /** 每条动态最多多少条评论。 */
    public int maxCommentsPerPost = 500;
    /** 发送给客户端的最近动态条数（更早的仍保存在文件夹里，只是不显示）。 */
    public int feedLimit = 200;
    /** 两次发动态之间至少间隔多少秒。 */
    public int postCooldownSeconds = 10;
    /** 两次评论之间至少间隔多少秒。 */
    public int commentCooldownSeconds = 2;
    /** 每个玩家每 10 分钟最多上传几张图（含头像）。 */
    public int uploadsPer10Minutes = 40;
    /** 每个玩家每 tick 最多下发多少字节的图片数据（默认约 4 MB/s）。 */
    public int downloadBytesPerTick = 200_000;
    /** 达到这个权限等级的玩家可以删除任何人的动态和评论。 */
    public int adminPermissionLevel = 2;
    /** 动态卡片上是否显示发帖时所在的维度和坐标。 */
    public boolean showLocation = true;

    void clamp() {
        maxImageBytes = Math.max(64 * 1024, Math.min(maxImageBytes, com.rhodesterminal.common.Limits.HARD_MAX_IMAGE_BYTES));
        maxImagesPerPost = Math.max(0, Math.min(maxImagesPerPost, com.rhodesterminal.common.Limits.HARD_MAX_IMAGES));
        maxPostChars = Math.max(10, Math.min(maxPostChars, com.rhodesterminal.common.Limits.HARD_MAX_POST_CHARS));
        maxCommentChars = Math.max(10, Math.min(maxCommentChars, com.rhodesterminal.common.Limits.HARD_MAX_COMMENT_CHARS));
        maxCommentsPerPost = Math.max(1, maxCommentsPerPost);
        feedLimit = Math.max(10, Math.min(feedLimit, 1000));
        postCooldownSeconds = Math.max(0, postCooldownSeconds);
        commentCooldownSeconds = Math.max(0, commentCooldownSeconds);
        uploadsPer10Minutes = Math.max(1, uploadsPer10Minutes);
        downloadBytesPerTick = Math.max(30_000, downloadBytesPerTick);
        adminPermissionLevel = Math.max(0, Math.min(adminPermissionLevel, 4));
    }
}
