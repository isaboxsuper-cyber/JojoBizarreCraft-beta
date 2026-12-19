package com.jojomod.item;

import com.jojomod.ModAttachments;
import com.jojomod.data.JojoData;
import com.jojomod.util.Combat;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Estaca de Madeira: o vampiro segura o botao direito para se cravar a estaca, morre e renasce humano (perde TODO o progresso de vampiro). */
public class WoodenStakeItem extends Item {
    public WoodenStakeItem(Properties props) {
        super(props);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 60;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.consume(stack);
        if (!sp.getData(ModAttachments.JOJO).vampire) {
            Combat.msg(sp, "stake_not_vampire");
            return InteractionResultHolder.fail(stack);
        }
        Combat.msg(sp, "stake_hold");
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer sp) {
            JojoData d = sp.getData(ModAttachments.JOJO);
            if (d.vampire) {
                d.vampire = false;
                d.aja = false;
                d.vampXp = 0;
                d.vampUnlocks = 0;
                d.blood = 20;
                d.sunscreen = 0;
                for (int i = 0; i < d.hotbar.size(); i++) {
                    if (d.hotbar.get(i).startsWith("vampire.")) d.hotbar.set(i, "");
                }
                if (!sp.isCreative()) stack.shrink(1);
                level.playSound(null, sp.blockPosition(), SoundEvents.WITHER_BREAK_BLOCK, SoundSource.PLAYERS, 1.0F, 0.7F);
                Combat.chat(sp, "stake_done");
                sp.hurt(sp.damageSources().genericKill(), Float.MAX_VALUE);
            }
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.jojomod.wooden_stake.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.jojomod.wooden_stake.tooltip2").withStyle(ChatFormatting.RED));
    }
}
