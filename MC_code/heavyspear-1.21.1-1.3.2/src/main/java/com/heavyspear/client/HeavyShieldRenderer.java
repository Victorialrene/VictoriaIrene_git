package com.heavyspear.client;

import com.heavyspear.HeavySpear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ShieldModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Renders the heavy shield with the vanilla shield model and a gray steel
 * texture, so it keeps the shield silhouette while matching the heavy spear.
 */
public final class HeavyShieldRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            HeavySpear.MODID,
            "textures/entity/heavy_shield_base.png"
    );

    private final ShieldModel model;

    public HeavyShieldRenderer(EntityModelSet models) {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), models);
        this.model = new ShieldModel(models.bakeLayer(ModelLayers.SHIELD));
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext context,
            PoseStack pose,
            MultiBufferSource buffer,
            int light,
            int overlay
    ) {
        pose.pushPose();
        pose.scale(1.0F, -1.0F, -1.0F);

        VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(
                buffer,
                RenderType.entitySolid(TEXTURE),
                true,
                stack.hasFoil()
        );
        model.handle().render(pose, consumer, light, overlay);
        model.plate().render(pose, consumer, light, overlay);

        pose.popPose();
    }
}
