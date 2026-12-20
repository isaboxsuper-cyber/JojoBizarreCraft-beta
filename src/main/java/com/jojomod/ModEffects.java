package com.jojomod;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Efeitos de pocao do mod. */
public class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, JojoMod.MOD_ID);

    /** Hamon sobre a Agua: o jogador anda na superficie (logica em util/WaterWalk, roda no cliente e no servidor). */
    public static final DeferredHolder<MobEffect, MobEffect> WATER_WALK = EFFECTS.register("water_walk",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x3CA0FF) {});

    /** Aplicado pelo Protetor Solar: o vampiro nao queima ao sol enquanto durar. */
    public static final DeferredHolder<MobEffect, MobEffect> SUN_PROTECTION = EFFECTS.register("sun_protection",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xFFD23C) {});
}
