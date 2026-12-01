package com.heavyspear.event;

import java.util.Map;
import java.util.WeakHashMap;

import com.heavyspear.HeavySpear;
import com.heavyspear.registry.ModItems;
import com.heavyspear.registry.ModMobEffects;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Handles the heavy shield's landing slam.  PlayerTickEvent is used instead of
 * LivingFallEvent so it also works when the player lands on a mob (where
 * {@code onGround()} is false) and so other mods cancelling fall damage do not
 * suppress the slam.
 */
public final class HeavyShieldEvents {
    private static final Map<Player, Float> LAST_FALL_DISTANCE = new WeakHashMap<>();
    private static final Map<Player, Long> LAST_PUSHBACK = new WeakHashMap<>();
    private static final float MIN_FALL_DISTANCE = 1.5F;
    private static final int PUSHBACK_COOLDOWN_TICKS = 10;

    private HeavyShieldEvents() {
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        float previousFall = LAST_FALL_DISTANCE.getOrDefault(player, 0.0F);
        boolean justLanded = previousFall > MIN_FALL_DISTANCE && player.fallDistance <= 0.1F;

        if (justLanded
                && !player.isSpectator()
                && !player.isPassenger()
                && !player.isFallFlying()
                && !player.isInWater()
                && !player.onClimbable()
                && hasHeavyShield(player)) {
            slam(player, previousFall);
            LAST_FALL_DISTANCE.put(player, 0.0F);
        } else {
            LAST_FALL_DISTANCE.put(player, player.fallDistance);
        }
    }

    /**
     * Heavy Shield retaliation: when its holder is attacked, all living
     * entities within 3 blocks are shoved away from the player.
     */
    public static void onPlayerHurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !hasHeavyShield(player)) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == player) {
            return;
        }

        long gameTime = player.serverLevel().getGameTime();
        Long last = LAST_PUSHBACK.get(player);
        if (last != null && gameTime - last < PUSHBACK_COOLDOWN_TICKS) {
            return;
        }
        LAST_PUSHBACK.put(player, gameTime);

        ServerLevel level = player.serverLevel();
        AABB area = player.getBoundingBox().inflate(3.0D);
        for (LivingEntity target : level.getEntitiesOfClass(
                LivingEntity.class,
                area,
                entity -> canPush(player, entity)
        )) {
            Vec3 difference = target.position().subtract(player.position());
            double horizontal = Math.sqrt(difference.x * difference.x + difference.z * difference.z);
            if (horizontal < 0.001D) {
                continue;
            }

            double resistance = target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            double power = 0.9D * (1.0D - resistance);
            target.push(
                    difference.x / horizontal * power,
                    0.55D,
                    difference.z / horizontal * power
            );
            target.hurtMarked = true;
            if (target instanceof ServerPlayer serverPlayer) {
                serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(serverPlayer));
            }
        }
    }

    private static boolean canPush(Player player, LivingEntity target) {
        return target != player
                && target.isAlive()
                && !target.isSpectator()
                && !player.isAlliedTo(target);
    }

    private static boolean hasHeavyShield(Player player) {
        return player.getMainHandItem().is(ModItems.HEAVY_SHIELD.get())
                || player.getOffhandItem().is(ModItems.HEAVY_SHIELD.get());
    }

    private static void slam(ServerPlayer player, float fallDistance) {
        ServerLevel level = player.serverLevel();
        float strength = Math.min(fallDistance, 30.0F);

        // Same impact particle event the mace uses for its ground smash.
        // Use the block below the player: the particle provider reads the
        // block state at this position, and the player's feet block is air.
        level.levelEvent(2013, player.getOnPos(), 750);

        SoundEvent sound = strength > 5.0F
                ? SoundEvents.MACE_SMASH_GROUND_HEAVY
                : SoundEvents.MACE_SMASH_GROUND;
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                sound,
                player.getSoundSource(),
                1.0F,
                1.0F
        );

        float damage = 4.0F + strength * 0.5F;
        DamageSource source = player.damageSources().playerAttack(player);
        AABB area = player.getBoundingBox().inflate(3.5D, 1.5D, 3.5D);

        boolean hitSomething = false;
        for (LivingEntity target : level.getEntitiesOfClass(
                LivingEntity.class,
                area,
                entity -> canHit(player, entity)
        )) {
            if (target.hurt(source, damage)) {
                hitSomething = true;
                if (target.isAlive()) {
                    int duration = Math.min(100, 40 + (int) (strength * 4.0F));
                    target.addEffect(new MobEffectInstance(ModMobEffects.STUN, duration, 0), player);
                }
            }
        }

        if (hitSomething) {
            grantSlamAdvancement(player);
        }
    }

    private static void grantSlamAdvancement(ServerPlayer player) {
        AdvancementHolder advancement = player.server.getAdvancements().get(
                ResourceLocation.fromNamespaceAndPath(HeavySpear.MODID, "heavy_shield_slam")
        );
        if (advancement != null) {
            player.getAdvancements().award(advancement, "slam");
        }
    }

    private static boolean canHit(Player player, LivingEntity target) {
        return target != player
                && target.isAlive()
                && !target.isSpectator()
                && !player.isAlliedTo(target)
                && target.getY() <= player.getY() + 0.75D;
    }
}
