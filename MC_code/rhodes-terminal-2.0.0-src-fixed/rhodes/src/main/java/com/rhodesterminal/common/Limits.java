package com.rhodesterminal.common;

/** 双端共用的硬性上限与校验。可调的数值在服务端的 config.json 里，会同步给客户端。 */
public final class Limits {
    private Limits() {}

    public static final int NAME_MIN = 2;
    public static final int NAME_MAX = 16;

    /** 每个上传/下载分片的字节数。原版客户端→服务端的自定义包上限是 32767 字节，留出余量。 */
    public static final int CHUNK = 30000;
    /** 网络层允许的单张图片最大字节数（硬上限，config 只能比它小）。 */
    public static final int HARD_MAX_IMAGE_BYTES = 8 * 1024 * 1024;
    public static final int HARD_MAX_CHUNKS = (HARD_MAX_IMAGE_BYTES + CHUNK - 1) / CHUNK;

    public static final int HARD_MAX_POST_CHARS = 2000;
    public static final int HARD_MAX_COMMENT_CHARS = 500;
    public static final int HARD_MAX_IMAGES = 9;
    public static final int MAX_STR = 8192;

    /** 名字合法性：2..16 个字符，不含控制字符和 §，首尾不能是空白。 */
    public static boolean isValidName(String name) {
        if (name == null) return false;
        if (!name.equals(name.strip())) return false;
        int len = name.codePointCount(0, name.length());
        if (len < NAME_MIN || len > NAME_MAX) return false;
        return name.codePoints().noneMatch(c -> Character.isISOControl(c) || c == '\u00a7');
    }

    /** 文本清洗：去掉 § 和除换行外的控制字符，去掉首尾空白，合并过多的空行。 */
    public static String cleanText(String s, int maxChars) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        s.codePoints().forEach(c -> {
            if (c == '\r') return;
            if (c == '\u00a7') return;
            if (c != '\n' && Character.isISOControl(c)) return;
            sb.appendCodePoint(c == '\t' ? ' ' : c);
        });
        String t = sb.toString().strip().replaceAll("\n{3,}", "\n\n");
        if (t.codePointCount(0, t.length()) > maxChars) {
            t = t.substring(0, t.offsetByCodePoints(0, maxChars));
        }
        return t;
    }

    public static boolean isHash(String s) {
        if (s == null || s.length() != 40) return false;
        for (int i = 0; i < 40; i++) {
            char c = s.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) return false;
        }
        return true;
    }

    public static String sha1(byte[] data) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder(40);
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 只接受 PNG / JPEG / GIF / BMP 的文件头。 */
    public static String imageExtension(byte[] d) {
        if (d.length > 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "png";
        if (d.length > 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) return "jpg";
        if (d.length > 6 && d[0] == 'G' && d[1] == 'I' && d[2] == 'F' && d[3] == '8') return "gif";
        if (d.length > 2 && d[0] == 'B' && d[1] == 'M') return "bmp";
        return null;
    }
}
