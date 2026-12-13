package com.rhodesterminal.network;

import com.rhodesterminal.RhodesTerminal;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S：提交注册（名字 + 头像编号）。 */
public record RegisterAccountPayload(String name, int avatar) implements CustomPacketPayload {
    public static final Type<RegisterAccountPayload> TYPE = new Type<>(RhodesTerminal.id("register_account"));
    public static final StreamCodec<ByteBuf, RegisterAccountPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), RegisterAccountPayload::name,
            ByteBufCodecs.VAR_INT, RegisterAccountPayload::avatar,
            RegisterAccountPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
