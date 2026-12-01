package com.heavyspear.event;

import com.heavyspear.registry.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * VanillaBackport's spear attack path is a custom stab that calls
 * {@code Entity#hurt} directly and does not go through
 * {@code Item#getAttackDamageBonus}. The mace's fall-based damage (Density)
 * therefore has to be added at the incoming-damage event instead.
 */
public final class HeavySpearCombatEvents {
    private HeavySpearCombatEvents() {
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel serverLevel)) {
            return;
        }

        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof LivingEntity attacker)) {
            return;
        }
        // Only direct melee hits; do not add fall damage to arrows or other projectiles.
        if (source.getDirectEntity() != attacker || event.getEntity() == attacker) {
            return;
        }
        if (!MaceItem.canSmashAttack(attacker)) {
            return;
        }

        ItemStack weapon = attacker.getMainHandItem();
        if (!weapon.is(ModItems.HEAVY_SPEAR.get())) {
            return;
        }

        float fallDistance = attacker.fallDistance;
        float bonus;
        if (fallDistance <= 3.0F) {
            bonus = 4.0F * fallDistance;
        } else if (fallDistance <= 8.0F) {
            bonus = 12.0F + 2.0F * (fallDistance - 3.0F);
        } else {
            bonus = 22.0F + (fallDistance - 8.0F);
        }

        // Density's smash_damage_per_fallen_block effect. The mace passes the
        // target as the "entity" argument here, so mirror that behavior.
        bonus += EnchantmentHelper.modifyFallBasedDamage(
                serverLevel,
                weapon,
                event.getEntity(),
                source,
                0.0F
        ) * fallDistance;

        event.setAmount(event.getAmount() + bonus);
    }
}
