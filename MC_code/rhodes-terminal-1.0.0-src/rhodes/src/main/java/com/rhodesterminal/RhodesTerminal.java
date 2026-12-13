package com.rhodesterminal;

import com.mojang.logging.LogUtils;
import com.rhodesterminal.network.ModNetwork;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(RhodesTerminal.MODID)
public class RhodesTerminal {
    public static final String MODID = "rhodesterminal";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RhodesTerminal(IEventBus modBus, ModContainer container) {
        modBus.addListener(ModNetwork::register);
        NeoForge.EVENT_BUS.addListener(ModNetwork::onPlayerLogin);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
