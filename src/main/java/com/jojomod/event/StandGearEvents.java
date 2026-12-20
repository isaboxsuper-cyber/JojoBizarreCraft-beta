package com.jojomod.event;

import com.jojomod.JojoMod;
import com.jojomod.ModAttachments;
import com.jojomod.data.StandGear;
import com.jojomod.network.ClientState;
import com.jojomod.util.Combat;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.minecraft.world.entity.player.Player;

/** Buffs das ferramentas equipadas no Stand: dano ao bater e mineracao (cliente e servidor), com desgaste. */
@EventBusSubscriber(modid = JojoMod.MOD_ID)
public class StandGearEvents {
    private static boolean active(Player p) {
        if (p.level().isClientSide) return ClientState.sync.standActive();
        return p.getData(ModAttachments.JOJO).standActive;
    }

    private static List<ItemStack> stacks(Player p) {
        if (p.level().isClientSide) return StandGear.fromSync(ClientState.sync.gear());
        return p.getData(ModAttachments.GEAR).list();
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed e) {
        Player p = e.getEntity();
        if (!active(p)) return;
        float best = e.getNewSpeed();
        for (ItemStack st : stacks(p)) {
            if (st.isEmpty()) continue;
            best = Math.max(best, st.getDestroySpeed(e.getState()));
        }
        e.setNewSpeed(best);
    }

    @SubscribeEvent
    public static void onHarvest(PlayerEvent.HarvestCheck e) {
        Player p = e.getEntity();
        if (e.canHarvest() || !active(p)) return;
        for (ItemStack st : stacks(p)) {
            if (!st.isEmpty() && st.isCorrectToolForDrops(e.getTargetBlock())) {
                e.setCanHarvest(true);
                return;
            }
        }
    }

    /** Ao quebrar um bloco, a ferramenta equipada mais rapida para ele perde durabilidade. */
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer sp) || sp.isCreative() || !active(sp)) return;
        BlockState state = e.getState();
        StandGear g = sp.getData(ModAttachments.GEAR);
        float held = sp.getMainHandItem().getDestroySpeed(state);
        int bi = -1;
        float best = Math.max(1.0F, held);
        for (int i = 0; i < StandGear.SLOTS; i++) {
            if (g.s[i].isEmpty()) continue;
            float sp2 = g.s[i].getDestroySpeed(state);
            if (sp2 > best) { best = sp2; bi = i; }
        }
        if (bi >= 0) g.s[bi].hurtAndBreak(1, sp.serverLevel(), sp, item -> { });
    }

    /** Golpes corpo a corpo do jogador somam o dano real das armas do Stand (e as desgastam). */
    @SubscribeEvent
    public static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer sp) || e.getSource().getDirectEntity() != sp) return;
        if (Combat.abilityHit || e.getEntity() == sp || !active(sp)) return;
        StandGear g = sp.getData(ModAttachments.GEAR);
        double extra = StandGear.extraDamage(g.list());
        if (extra <= 0) return;
        e.setAmount(e.getAmount() + (float) extra);
        if (sp.isCreative()) return;
        for (int i : new int[] {0, 3}) {
            if (!g.s[i].isEmpty()) g.s[i].hurtAndBreak(1, sp.serverLevel(), sp, item -> { });
        }
    }
}
