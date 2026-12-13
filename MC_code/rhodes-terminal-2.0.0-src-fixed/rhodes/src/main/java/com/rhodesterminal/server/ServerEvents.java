package com.rhodesterminal.server;

import com.mojang.brigadier.CommandDispatcher;
import com.rhodesterminal.network.Packets.Profile;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** 服务端生命周期、登录同步、每 tick 下发图片、管理命令。 */
public final class ServerEvents {
    private ServerEvents() {}

    public static void register(IEventBus bus) {
        bus.addListener(ServerEvents::onStarting);
        bus.addListener(ServerEvents::onStopped);
        bus.addListener(ServerEvents::onLogin);
        bus.addListener(ServerEvents::onLogout);
        bus.addListener(ServerEvents::onTick);
        bus.addListener(ServerEvents::onCommands);
    }

    private static void onStarting(ServerStartingEvent event) {
        Transfers.clearAll();
        ServerHandlers.clearAll();
        CommunityStore.start(event.getServer());
    }

    private static void onStopped(ServerStoppedEvent event) {
        CommunityStore.stop();
        Transfers.clearAll();
        ServerHandlers.clearAll();
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        CommunityStore store = CommunityStore.get();
        if (store != null && event.getEntity() instanceof ServerPlayer p) {
            ServerHandlers.sendProfile(p, store, Profile.SYNC);
            ServerHandlers.sendFeed(p, store);
        }
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Transfers.forget(event.getEntity().getUUID());
        ServerHandlers.forget(event.getEntity().getUUID());
    }

    private static void onTick(ServerTickEvent.Post event) {
        CommunityStore store = CommunityStore.get();
        if (store != null) Transfers.tick(event.getServer(), store);
    }

    private static void onCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("rhodesterminal")
                .requires(s -> s.hasPermission(3))
                .then(Commands.literal("reload").executes(c -> {
                    CommunityStore store = CommunityStore.get();
                    if (store == null) return 0;
                    store.loadAll();
                    MinecraftServer server = c.getSource().getServer();
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) ServerHandlers.sendProfile(p, store, Profile.SYNC);
                    ServerHandlers.broadcastFeed(server, store);
                    c.getSource().sendSuccess(() -> Component.translatableWithFallback("command.rhodesterminal.reloaded", "Reloaded: %s profiles, %s posts, %s images",
                            store.profiles().size(), store.allPosts().size(), store.imageCount()), true);
                    return 1;
                }))
                .then(Commands.literal("cleanimages").executes(c -> {
                    CommunityStore store = CommunityStore.get();
                    if (store == null) return 0;
                    int n = store.cleanUnusedImages();
                    c.getSource().sendSuccess(() -> Component.translatableWithFallback("command.rhodesterminal.cleaned", "Removed %s unused images", n), true);
                    return n;
                }))
                .then(Commands.literal("stats").executes(c -> {
                    CommunityStore store = CommunityStore.get();
                    if (store == null) return 0;
                    c.getSource().sendSuccess(() -> Component.translatableWithFallback("command.rhodesterminal.stats", "%s profiles, %s posts, %s images | folder: %s",
                            store.profiles().size(), store.allPosts().size(), store.imageCount(),
                            store.root().toString()), false);
                    return 1;
                })));
    }
}
