package com.heavyspear.client;

import com.blackgear.platform.client.GameRendering;
import com.heavyspear.HeavySpear;
import com.heavyspear.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

@SuppressWarnings("removal")
@EventBusSubscriber(modid = HeavySpear.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HeavySpearClient {
    private HeavySpearClient() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        GameRendering.registerItemLikeRenderers(
                renderers -> renderers.simple(HeavySpearRenderer.INSTANCE, ModItems.HEAVY_SPEAR.get())
        );

        ItemProperties.register(
                ModItems.HEAVY_SHIELD.get(),
                ResourceLocation.withDefaultNamespace("blocking"),
                (stack, level, entity, seed) ->
                        entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F
        );
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private HeavyShieldRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new HeavyShieldRenderer(Minecraft.getInstance().getEntityModels());
                }
                return renderer;
            }
        }, ModItems.HEAVY_SHIELD.get());
    }
}
