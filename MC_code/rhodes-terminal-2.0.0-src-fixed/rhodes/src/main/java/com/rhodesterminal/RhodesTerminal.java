package com.rhodesterminal;

import com.mojang.logging.LogUtils;
import com.rhodesterminal.network.ModNetwork;
import com.rhodesterminal.server.CommunityStore;
import com.rhodesterminal.server.ServerEvents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * 公共入口（客户端和专用服务端都会加载）。
 * 这里只注册网络包和服务端事件，不碰任何客户端类。
 */
@Mod(RhodesTerminal.MODID)
public class RhodesTerminal {
    public static final String MODID = "rhodesterminal";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RhodesTerminal(IEventBus modBus, ModContainer container) {
        modBus.addListener(ModNetwork::register);
        ServerEvents.register(NeoForge.EVENT_BUS);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    /** 方便在服务端代码里拿到存储；服务端未启动时为 null。 */
    public static CommunityStore store() {
        return CommunityStore.get();
    }
}
