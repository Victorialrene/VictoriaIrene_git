package com.rhodesterminal.network;

import com.rhodesterminal.account.AccountData;
import com.rhodesterminal.account.TerminalAccount;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    private ModNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(RequestAccountPayload.TYPE, RequestAccountPayload.STREAM_CODEC, ModNetwork::handleRequest);
        registrar.playToServer(RegisterAccountPayload.TYPE, RegisterAccountPayload.STREAM_CODEC, ModNetwork::handleRegister);
        // 客户端处理类只在 lambda 真正执行时才加载，专用服务端不会碰到它
        registrar.playToClient(SyncAccountPayload.TYPE, SyncAccountPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        com.rhodesterminal.client.ClientPayloadHandler.onSync(payload)));
    }

    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            sendSync(player, SyncAccountPayload.STATUS_SYNC);
        }
    }

    private static void handleRequest(RequestAccountPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                sendSync(player, SyncAccountPayload.STATUS_SYNC);
            }
        });
    }

    private static void handleRegister(RegisterAccountPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            AccountData data = AccountData.get(player.server);

            // 已有账户：不覆盖，直接把现有账户发回去
            if (data.get(player.getUUID()) != null) {
                sendSync(player, SyncAccountPayload.STATUS_REGISTERED);
                return;
            }
            String name = payload.name().strip();
            if (!TerminalAccount.isValidName(name) || !TerminalAccount.isValidAvatar(payload.avatar())) {
                sendSync(player, SyncAccountPayload.STATUS_INVALID);
                return;
            }
            if (data.isNameTaken(name)) {
                sendSync(player, SyncAccountPayload.STATUS_NAME_TAKEN);
                return;
            }
            data.put(player.getUUID(), new TerminalAccount(name, payload.avatar(), System.currentTimeMillis()));
            sendSync(player, SyncAccountPayload.STATUS_REGISTERED);
        });
    }

    private static void sendSync(ServerPlayer player, int status) {
        TerminalAccount acc = AccountData.get(player.server).get(player.getUUID());
        SyncAccountPayload out = acc == null
                ? new SyncAccountPayload(false, "", 0, 0L, status)
                : new SyncAccountPayload(true, acc.name(), acc.avatar(), acc.createdAt(), status);
        PacketDistributor.sendToPlayer(player, out);
    }
}
