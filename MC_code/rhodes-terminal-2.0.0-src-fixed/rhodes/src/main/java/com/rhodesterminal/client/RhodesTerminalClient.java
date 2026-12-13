package com.rhodesterminal.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.rhodesterminal.RhodesTerminal;
import com.rhodesterminal.client.image.RemoteImages;
import com.rhodesterminal.client.image.Uploader;
import com.rhodesterminal.client.screen.BootScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** 仅客户端加载：按键、每 tick 推进上传/下载、退出世界时清缓存。 */
@Mod(value = RhodesTerminal.MODID, dist = Dist.CLIENT)
public class RhodesTerminalClient {
    public static final KeyMapping OPEN_TERMINAL = new KeyMapping(
            "key.rhodesterminal.open",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_O,
            "key.categories.rhodesterminal");

    public RhodesTerminalClient(IEventBus modBus) {
        modBus.addListener(RhodesTerminalClient::registerKeys);
        NeoForge.EVENT_BUS.addListener(RhodesTerminalClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(RhodesTerminalClient::onLoggingOut);
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_TERMINAL);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != null) {
            Uploader.tick();
            RemoteImages.tick();
        }
        while (OPEN_TERMINAL.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                mc.setScreen(new BootScreen());
            }
        }
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.reset();
        Uploader.clear();
        RemoteImages.clear();
    }
}
