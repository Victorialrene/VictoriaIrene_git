package com.rhodesterminal.account;

import net.minecraft.nbt.CompoundTag;

/** 一个终端账户。avatar 是内置头像编号 (0..Avatars.COUNT-1)。 */
public record TerminalAccount(String name, int avatar, long createdAt) {
    public static final int NAME_MIN = 2;
    public static final int NAME_MAX = 16;
    public static final int AVATAR_COUNT = 8;

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("name", name);
        tag.putInt("avatar", avatar);
        tag.putLong("createdAt", createdAt);
        return tag;
    }

    public static TerminalAccount load(CompoundTag tag) {
        return new TerminalAccount(tag.getString("name"), tag.getInt("avatar"), tag.getLong("createdAt"));
    }

    /** 名字合法性：长度 2..16，不含控制字符和 §。 */
    public static boolean isValidName(String name) {
        if (name == null) return false;
        String t = name.strip();
        int len = t.codePointCount(0, t.length());
        if (len < NAME_MIN || len > NAME_MAX) return false;
        return t.codePoints().noneMatch(c -> Character.isISOControl(c) || c == '\u00a7');
    }

    public static boolean isValidAvatar(int avatar) {
        return avatar >= 0 && avatar < AVATAR_COUNT;
    }
}
