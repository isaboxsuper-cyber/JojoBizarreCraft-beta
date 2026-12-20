package com.jojomod.util;

import com.jojomod.JojoMod;
import com.jojomod.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Hamon sobre a Agua. Roda no cliente E no servidor (o efeito e sincronizado), senao o cliente
 * "afunda" e o servidor puxa de volta, causando tremedeira. Segue a altura real da superficie.
 */
@EventBusSubscriber(modid = JojoMod.MOD_ID)
public class WaterWalk {
    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Pre e) {
        step(e.getEntity());
    }

    private static boolean water(Level l, BlockPos p) {
        return l.getFluidState(p).is(FluidTags.WATER);
    }

    static void step(Player p) {
        if (!p.hasEffect(ModEffects.WATER_WALK) || p.isSpectator() || p.getAbilities().flying
                || p.isShiftKeyDown() || p.isPassenger()) return;
        Level l = p.level();
        BlockPos c = BlockPos.containing(p.getX(), p.getY() + 0.05, p.getZ());
        if (!water(l, c)) {
            c = c.below();
            if (!water(l, c)) return;
        }
        int guard = 0;
        while (guard++ < 24 && water(l, c.above())) c = c.above();
        FluidState fs = l.getFluidState(c);
        double surf = c.getY() + fs.getHeight(l, c);
        Vec3 v = p.getDeltaMovement();
        if (v.y > 0.1 || p.getY() > surf + 0.15) return; // pulando / no ar acima da agua
        double dy = surf - p.getY();
        double vy = dy > 0 ? Math.min(dy, 0.3) : Math.max(v.y, dy);
        p.setDeltaMovement(v.x, vy, v.z);
        p.setOnGround(true);
        p.fallDistance = 0;
    }
}
