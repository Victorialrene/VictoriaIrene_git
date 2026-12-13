package com.rhodesterminal.client;

import com.rhodesterminal.network.SyncAccountPayload;

/** 客户端缓存的"我的账户"，由服务端同步。 */
public final class ClientAccount {
    private ClientAccount() {}

    private static boolean hasAccount;
    private static String name = "";
    private static int avatar;
    private static long createdAt;
    private static int generation; // 每收到一次同步 +1，开屏用它判断"服务端已回复"

    static void apply(SyncAccountPayload p) {
        hasAccount = p.hasAccount();
        name = p.name();
        avatar = p.avatar();
        createdAt = p.createdAt();
        generation++;
    }

    static void reset() {
        hasAccount = false;
        name = "";
        avatar = 0;
        createdAt = 0;
        generation = 0;
    }

    public static boolean hasAccount() { return hasAccount; }
    public static String name() { return name; }
    public static int avatar() { return avatar; }
    public static long createdAt() { return createdAt; }
    public static int generation() { return generation; }
}
