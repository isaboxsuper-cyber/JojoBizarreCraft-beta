package com.jojomod.event;

import com.jojomod.JojoMod;
import com.jojomod.ModAttachments;
import com.jojomod.StandManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** O Stand so soca quando o jogador realmente bate numa entidade ou comeca/termina de quebrar um bloco. */
@EventBusSubscriber(modid = JojoMod.MOD_ID)
public class StandPunchEvents {
    private static boolean ready(ServerPlayer p) {
        var d = p.getData(ModAttachments.JOJO);
        return d.standActive;
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !ready(p)) return;
        Entity t = e.getTarget();
        Vec3 eye = p.getEyePosition();
        double dist = t.getBoundingBox().getCenter().distanceTo(eye) + 0.5;
        StandManager.punch(p, dist);
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !ready(p)) return;
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        Vec3 eye = p.getEyePosition();
        double dist = Vec3.atCenterOf(e.getPos()).distanceTo(eye) + 0.3;
        StandManager.punch(p, dist);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !ready(p)) return;
        double dist = Vec3.atCenterOf(e.getPos()).distanceTo(p.getEyePosition()) + 0.3;
        StandManager.punch(p, dist);
    }
}
