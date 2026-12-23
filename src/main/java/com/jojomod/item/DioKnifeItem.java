package com.jojomod.item;

import com.jojomod.entity.DioKnifeEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Facas do Dio: botao direito arremessa uma; agachado arremessa um leque de 3. */
public class DioKnifeItem extends Item {
    public DioKnifeItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        int n = player.isShiftKeyDown() ? Math.min(3, player.isCreative() ? 3 : stack.getCount()) : 1;
        if (!level.isClientSide) {
            for (int i = 0; i < n; i++) {
                DioKnifeEntity k = new DioKnifeEntity(level, player);
                float off = n == 1 ? 0.0F : (i - 1) * 10.0F;
                k.shootFromRotation(player, player.getXRot(), player.getYRot() + off, 0.0F, 2.6F, 0.6F);
                level.addFreshEntity(k);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.8F, 1.7F);
        }
        player.getCooldowns().addCooldown(this, 8);
        if (!player.isCreative()) stack.shrink(n);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.jojomod.dio_knife.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
