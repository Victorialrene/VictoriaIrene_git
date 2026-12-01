package com.heavyspear.registry;

import com.heavyspear.HeavySpear;
import com.heavyspear.effect.StunEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMobEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, HeavySpear.MODID);

    public static final DeferredHolder<MobEffect, StunEffect> STUN =
            EFFECTS.register("stun", StunEffect::new);

    private ModMobEffects() {
    }

    public static void register(IEventBus modEventBus) {
        EFFECTS.register(modEventBus);
    }
}
