package com.jojomod;

import com.jojomod.data.JojoData;
import com.jojomod.network.Sync;
import com.jojomod.util.Awards;
import com.jojomod.util.Combat;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Recebe as acoes do cliente (0 stand, 1 usar habilidade, 2 vampiro, 3 arvore, 4 hotbar, 5 modo de combate, 6 arvore do vampiro). */
public final class AbilityHandler {
    private AbilityHandler() {}

    public static void handle(ServerPlayer p, int type, String arg) {
        switch (type) {
            case 0 -> toggleStand(p);
            case 1 -> useAbility(p, arg);
            case 2 -> toggleVampire(p);
            case 3 -> Stands.buy(p, arg);
            case 4 -> setHotbar(p, arg);
            case 5 -> toggleCombat(p);
            case 6 -> VampireTree.buy(p, arg);
            case 9 -> com.jojomod.data.StandGear.equip(p, p.getData(ModAttachments.GEAR), arg);
            case 10 -> com.jojomod.data.StandGear.unequip(p, p.getData(ModAttachments.GEAR), arg);
            case 8 -> StandManager.mark(p, "s".equals(arg));
            case 7 -> StandManager.setBlock(p, "1".equals(arg));
            default -> { }
        }
    }

    private static void toggleStand(ServerPlayer p) {
        JojoData d = p.getData(ModAttachments.JOJO);
        if (d.stand.isEmpty() || !Stands.exists(d.stand)) {
            Combat.msg(p, "no_stand");
            return;
        }
        d.standActive = !d.standActive;
        if (d.standActive) {
            StandSounds.summon(p, d.stand);
        } else {
            ((ServerLevel) p.level()).playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.PLAYERS, 0.6F, 1.5F);
            if (!(d.vampire || d.hamon)) d.combat = false;
        }
        Combat.msg(p, d.standActive ? "stand_on" : "stand_off", Component.translatable("stand.jojomod." + d.stand));
    }

    private static void toggleCombat(ServerPlayer p) {
        JojoData d = p.getData(ModAttachments.JOJO);
        boolean any = d.standActive || d.vampire || d.hamon;
        if (!any) {
            Combat.msg(p, "combat_none");
            return;
        }
        d.combat = !d.combat;
        if (!d.combat) StandManager.setBlock(p, false);
        Combat.msg(p, d.combat ? "combat_on" : "combat_off");
    }

    private static void setHotbar(ServerPlayer p, String arg) {
        int bar = arg.indexOf('|');
        if (bar < 0) return;
        int slot;
        try {
            slot = Integer.parseInt(arg.substring(0, bar));
        } catch (NumberFormatException e) {
            return;
        }
        String id = arg.substring(bar + 1);
        JojoData d = p.getData(ModAttachments.JOJO);
        if (!id.isEmpty()) {
            AbilityList.Entry e = AbilityList.find(AbilityList.all(Sync.snapshot(p)), id);
            if (e == null || !e.unlocked()) return;
        }
        Hotbar.set(d, slot, id);
    }

    private static void toggleVampire(ServerPlayer p) {
        JojoData d = p.getData(ModAttachments.JOJO);
        if (p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.AJA_MASK.get())) {
            useAjaMask(p);
            return;
        }
        if (d.vampire) {
            // Sem volta: so a Estaca de Madeira faz renascer humano
            Combat.msg(p, "vampire_permanent");
            return;
        }
        if (!p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.STONE_MASK.get())) {
            Combat.msg(p, "need_mask");
            return;
        }
        ItemStack maskStack = p.getItemBySlot(EquipmentSlot.HEAD);
        if (!p.isCreative() && com.jojomod.item.BloodItems.state(maskStack) != com.jojomod.item.BloodItems.BLOOD) {
            Combat.msg(p, "need_blood_mask");
            return;
        }
        // o sangue da mascara e consumido na transformacao (a mascara volta ao normal, ou Aja se ja tiver a pedra)
        com.jojomod.item.BloodItems.setState(maskStack, com.jojomod.item.BloodItems.NORMAL);
        maskStack.hurtAndBreak(1, p, EquipmentSlot.HEAD);
        if (p.getHealth() > 5.0F) p.hurt(p.damageSources().generic(), 4.0F);
        d.vampire = true;
        d.blood = 20;
        for (VampireTree.Node n : VampireTree.NODES) if (n.start()) Hotbar.add(d, "vampire." + n.id());
        ServerLevel lvl = (ServerLevel) p.level();
        lvl.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 1.0, p.getZ(), 40, 0.5, 0.8, 0.5, 0.05);
        lvl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, p.getX(), p.getY() + 1.5, p.getZ(), 15, 0.3, 0.3, 0.3, 0.1);
        lvl.playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.8F, 0.6F);
        Combat.chat(p, "vampire_on");
        Awards.grant(p, "phantom_blood");
    }

    /** Botao direito na Pedra de Aja: encaixa a pedra na Mascara de Aja (na cabeca ou na outra mao). Nao ativa nada. */
    public static void insertAjaStone(ServerPlayer p, net.minecraft.world.InteractionHand hand) {
        ItemStack stone = p.getItemInHand(hand);
        ItemStack mask = p.getItemBySlot(EquipmentSlot.HEAD);
        if (!mask.is(ModItems.AJA_MASK.get())) {
            ItemStack other = p.getItemInHand(hand == net.minecraft.world.InteractionHand.MAIN_HAND
                    ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
            if (other.is(ModItems.AJA_MASK.get())) mask = other;
            else { Combat.msg(p, "aja_need_mask"); return; }
        }
        if (com.jojomod.item.BloodItems.state(mask) == com.jojomod.item.BloodItems.AJA) {
            Combat.msg(p, "aja_inserted_already");
            return;
        }
        if (!p.isCreative()) stone.shrink(1);
        com.jojomod.item.BloodItems.setState(mask, com.jojomod.item.BloodItems.AJA);
        ((ServerLevel) p.level()).playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.8F);
        Combat.msg(p, "aja_inserted");
    }

    /** Mascara de Aja na cabeca + V: ativa a Pedra de Aja (imunidade ao sol e bonus permanentes). Encaixa a pedra do inventario se faltar. */
    public static void useAjaMask(ServerPlayer p) {
        JojoData d = p.getData(ModAttachments.JOJO);
        ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
        if (!head.is(ModItems.AJA_MASK.get())) {
            Combat.msg(p, "aja_need");
            return;
        }
        if (!d.vampire) {
            Combat.msg(p, "aja_need_vampire");
            return;
        }
        if (d.aja) {
            Combat.msg(p, "aja_already");
            return;
        }
        if (com.jojomod.item.BloodItems.state(head) != com.jojomod.item.BloodItems.AJA) {
            ItemStack stone = ItemStack.EMPTY;
            for (ItemStack s : p.getInventory().items) {
                if (s.is(ModItems.RED_STONE_OF_AJA.get())) { stone = s; break; }
            }
            if (stone.isEmpty() && p.getOffhandItem().is(ModItems.RED_STONE_OF_AJA.get())) stone = p.getOffhandItem();
            if (stone.isEmpty() && !p.isCreative()) {
                Combat.msg(p, "aja_need_stone");
                return;
            }
            if (!p.isCreative()) stone.shrink(1);
            com.jojomod.item.BloodItems.setState(head, com.jojomod.item.BloodItems.AJA);
        }
        d.aja = true;
        ServerLevel sl = (ServerLevel) p.level();
        sl.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1, p.getZ(), 40, 0.5, 0.8, 0.5, 0.1);
        sl.playSound(null, p.blockPosition(), ModSounds.AJA_ACTIVATE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        Combat.chat(p, "aja_used");
        Awards.grant(p, "red_stone");
    }

    private static void useAbility(ServerPlayer p, String id) {
        JojoData d = p.getData(ModAttachments.JOJO);
        List<AbilityList.Entry> list = AbilityList.all(Sync.snapshot(p));
        AbilityList.Entry entry = AbilityList.find(list, id);
        if (entry == null) {
            Combat.msg(p, "ability_unavailable");
            return;
        }
        if (!entry.unlocked()) {
            Combat.msg(p, "ability_locked");
            return;
        }
        if (id.startsWith("hamon.")) {
            HamonAbilities.run(p, id.substring(6));
        } else if (id.startsWith("vampire.")) {
            VampireAbilities.run(p, id.substring(8));
        } else {
            if (!d.standActive) {
                Combat.msg(p, "stand_not_summoned");
                return;
            }
            int dot = id.indexOf('.');
            StandAbilities.run(p, id.substring(0, dot), id.substring(dot + 1));
        }
    }
}
