package com.rhodesterminal.network;

import com.rhodesterminal.RhodesTerminal;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C：把账户状态告诉客户端。
 * status: 见下面的常量；STATUS_SYNC 是普通同步，其余是对注册请求的回复。
 */
public record SyncAccountPayload(boolean hasAccount, String name, int avatar, long createdAt, int status)
        implements CustomPacketPayload {
    public static final int STATUS_SYNC = 0;
    public static final int STATUS_REGISTERED = 1;
    public static final int STATUS_NAME_TAKEN = 2;
    public static final int STATUS_INVALID = 3;

    public static final Type<SyncAccountPayload> TYPE = new Type<>(RhodesTerminal.id("sync_account"));
    public static final StreamCodec<ByteBuf, SyncAccountPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SyncAccountPayload::hasAccount,
            ByteBufCodecs.stringUtf8(64), SyncAccountPayload::name,
            ByteBufCodecs.VAR_INT, SyncAccountPayload::avatar,
            ByteBufCodecs.VAR_LONG, SyncAccountPayload::createdAt,
            ByteBufCodecs.VAR_INT, SyncAccountPayload::status,
            SyncAccountPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
