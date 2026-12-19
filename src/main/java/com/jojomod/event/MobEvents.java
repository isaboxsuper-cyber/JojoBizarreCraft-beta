package com.jojomod.event;

import com.jojomod.JojoMod;
import com.jojomod.entity.VampireMobs;
import com.jojomod.util.Combat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Vampiros-mob (ghouls do Broto de Carne etc.): IA e queima ao sol. */
@EventBusSubscriber(modid = JojoMod.MOD_ID)
public class MobEvents {

    /** Reaplica a IA ao recarregar o chunk. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getEntity() instanceof PathfinderMob mob && VampireMobs.is(mob)) VampireMobs.applyAi(mob);
    }

    /** Vampiros-mob queimam ao sol. */
    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        Entity e = event.getEntity();
        if (!(e instanceof PathfinderMob mob) || mob.tickCount % 20 != 0) return;
        if (mob.level().isClientSide() || !VampireMobs.is(mob)) return;
        ServerLevel lvl = (ServerLevel) mob.level();
        lvl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
        if (Combat.exposedToSun(mob)) mob.setRemainingFireTicks(100);
    }
}
