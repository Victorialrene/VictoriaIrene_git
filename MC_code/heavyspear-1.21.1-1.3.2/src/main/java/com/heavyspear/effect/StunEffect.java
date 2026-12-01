package com.heavyspear.effect;

import com.heavyspear.HeavySpear;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * "Stunned": movement and attack damage are reduced to zero, and mob AI is
 * stopped each tick so the target visibly freezes for a short time.
 */
public class StunEffect extends MobEffect {
    private static final ResourceLocation SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(HeavySpear.MODID, "stun_speed");
    private static final ResourceLocation ATTACK_ID =
            ResourceLocation.fromNamespaceAndPath(HeavySpear.MODID, "stun_attack");

    @SuppressWarnings("this-escape")
    public StunEffect() {
        super(MobEffectCategory.HARMFUL, 0x8B99AD);
        addAttributeModifier(
                Attributes.MOVEMENT_SPEED,
                SPEED_ID,
                -1.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        );
        addAttributeModifier(
                Attributes.ATTACK_DAMAGE,
                ATTACK_ID,
                -1.0D,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        );
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        entity.setDeltaMovement(0.0D, entity.getDeltaMovement().y, 0.0D);
        entity.setSprinting(false);
        entity.stopUsingItem();
        if (entity instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.setTarget(null);
            mob.setAggressive(false);
        }
        return true;
    }
}
