package com.heavyspear.registry;

import java.util.List;

import com.heavyspear.HeavySpear;
import com.heavyspear.item.HeavyShieldItem;
import com.heavyspear.item.HeavySpearItem;
import com.heavyspear.item.HeavySpearTier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SmithingTemplateItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HeavySpear.MODID);

    public static final DeferredItem<HeavySpearItem> HEAVY_SPEAR = ITEMS.register(
            "heavy_spear",
            () -> new HeavySpearItem(
                    HeavySpearTier.INSTANCE,
                    new Item.Properties()
                            .fireResistant()
                            .rarity(Rarity.RARE)
            )
    );

    public static final DeferredItem<HeavyShieldItem> HEAVY_SHIELD = ITEMS.register(
            "heavy_shield",
            () -> new HeavyShieldItem(
                    new Item.Properties()
                            .durability(672)
                            .rarity(Rarity.RARE)
            )
    );

    public static final DeferredItem<SmithingTemplateItem> HEAVY_TEMPLATE = ITEMS.register(
            "heavy_template",
            () -> new SmithingTemplateItem(
                    Component.translatable("item.heavyspear.heavy_template.applies_to"),
                    Component.translatable("item.heavyspear.heavy_template.ingredients"),
                    Component.translatable("item.heavyspear.heavy_template.upgrade"),
                    Component.translatable("item.heavyspear.heavy_template.base_slot_description"),
                    Component.translatable("item.heavyspear.heavy_template.additions_slot_description"),
                    List.of(ResourceLocation.withDefaultNamespace("item/empty_slot_sword")),
                    List.of(ResourceLocation.withDefaultNamespace("item/empty_slot_ingot"))
            )
    );

    private ModItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
