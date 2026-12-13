package com.rhodesterminal.network;

import com.rhodesterminal.RhodesTerminal;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S：打开终端时向服务端询问"我有没有账户"。 */
public record RequestAccountPayload() implements CustomPacketPayload {
    public static final RequestAccountPayload INSTANCE = new RequestAccountPayload();
    public static final Type<RequestAccountPayload> TYPE = new Type<>(RhodesTerminal.id("request_account"));
    public static final StreamCodec<ByteBuf, RequestAccountPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
