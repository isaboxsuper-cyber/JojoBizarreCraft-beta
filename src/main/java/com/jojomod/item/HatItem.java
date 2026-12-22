package com.jojomod.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * Chapeu cosmetico (vai na cabeca). Tem duas cores: a do feltro (la usada no craft) e a da faixa (corante).
 * Para criar outros chapeus: crie outro HatItem (com seu modelo tintado: tintindex 0 = feltro, 1 = faixa),
 * registre-o com HatItem.define(...) e ele passa a ser feito pelo craft "hat_dye" (la + corante + linha + ingrediente extra).
 */
public class HatItem extends Item implements Equipable {
    /** Definicao de um chapeu para o craft: item resultante e ingrediente extra opcional (null = so la + corante + linha). */
    public record Def(Supplier<? extends Item> hat, Supplier<? extends Item> extra) {}

    public static final List<Def> DEFS = new ArrayList<>();

    public static void define(Supplier<? extends Item> hat, Supplier<? extends Item> extra) {
        DEFS.add(new Def(hat, extra));
    }

    private final int defaultFelt, defaultBand;

    public HatItem(Properties props, int defaultFelt, int defaultBand) {
        super(props);
        this.defaultFelt = defaultFelt;
        this.defaultBand = defaultBand;
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    public static void setColors(ItemStack stack, int felt, int band) {
        CompoundTag t = new CompoundTag();
        t.putInt("felt", felt);
        t.putInt("band", band);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    /** tintIndex 0 = feltro, 1 = faixa (RGB). */
    public static int color(ItemStack stack, int tintIndex) {
        int def = stack.getItem() instanceof HatItem h ? (tintIndex == 0 ? h.defaultFelt : h.defaultBand) : 0xFFFFFF;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return def;
        CompoundTag t = cd.copyTag();
        String k = tintIndex == 0 ? "felt" : "band";
        return t.contains(k) ? t.getInt(k) & 0xFFFFFF : def;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.jojomod.hat.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
