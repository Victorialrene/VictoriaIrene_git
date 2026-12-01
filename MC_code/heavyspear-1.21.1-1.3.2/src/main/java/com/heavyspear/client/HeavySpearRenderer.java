package com.heavyspear.client;

import java.util.Set;

import com.blackgear.platform.client.v2.render.ItemRendererRegistry;
import com.blackgear.platform.core.util.event.ResultHolder;
import com.heavyspear.HeavySpear;
import net.minecraft.client.renderer.ItemModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Swaps the inventory model for a separate in-hand model.  The inventory
 * texture stays the shorter 16x16 sprite; the in-hand sprite keeps the same
 * head size but has a much longer shaft and uses the vanilla spear pose.
 */
public final class HeavySpearRenderer implements ItemRendererRegistry.Renderer {
    public static final HeavySpearRenderer INSTANCE = new HeavySpearRenderer();

    private static final ModelResourceLocation HAND_MODEL = new ModelResourceLocation(
            ResourceLocation.fromNamespaceAndPath(HeavySpear.MODID, "heavy_spear_in_hand"),
            "inventory"
    );

    private HeavySpearRenderer() {
    }

    @Override
    public ResultHolder<BakedModel> renderFirstPerson(ItemStack stack, ItemDisplayContext context, ItemModelShaper shaper) {
        if (context == ItemDisplayContext.GUI
                || context == ItemDisplayContext.FIXED
                || context == ItemDisplayContext.GROUND) {
            return ResultHolder.pass();
        }
        return handModel(shaper);
    }

    @Override
    public ResultHolder<BakedModel> renderThirdPerson(ItemStack stack, ItemModelShaper shaper) {
        // This hook also feeds the GUI/static model lookup.  Returning the
        // hand model here would replace the inventory icon; actual hand
        // rendering is selected by renderFirstPerson(context).
        return ResultHolder.pass();
    }

    @Override
    public Set<ModelResourceLocation> registerModels() {
        return Set.of(HAND_MODEL);
    }

    private static ResultHolder<BakedModel> handModel(ItemModelShaper shaper) {
        return ResultHolder.submit(shaper.getModelManager().getModel(HAND_MODEL));
    }
}
