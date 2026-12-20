package com.jojomod.data;

import com.jojomod.util.Combat;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Inventario do Stand: 4 slots (0 arma, 1 picareta, 2 pa/machado/enxada, 3 extra). As ferramentas equipadas
 * dao ao usuario os atributos reais delas (dano ao bater, velocidade de mineracao) e gastam durabilidade.
 */
public class StandGear {
    public static final int SLOTS = 4;
    public final ItemStack[] s = new ItemStack[SLOTS];

    public StandGear() {
        Arrays.fill(s, ItemStack.EMPTY);
    }

    public StandGear(List<ItemStack> l) {
        this();
        for (int i = 0; i < Math.min(SLOTS, l.size()); i++) s[i] = l.get(i);
    }

    public List<ItemStack> list() {
        return new ArrayList<>(Arrays.asList(s));
    }

    public static final MapCodec<StandGear> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("items").forGetter(StandGear::list)).apply(i, StandGear::new));

    // ---------- regras ----------
    public static boolean accepts(int slot, ItemStack st) {
        if (st.isEmpty()) return false;
        Item it = st.getItem();
        boolean sword = it instanceof SwordItem, axe = it instanceof AxeItem, pick = it instanceof PickaxeItem;
        boolean dig = it instanceof DiggerItem;
        return switch (slot) {
            case 0 -> sword || axe;
            case 1 -> pick;
            case 2 -> dig && !pick;
            case 3 -> sword || dig;
            default -> false;
        };
    }

    /** Dano de ataque que a ferramenta soma (atributo real dela). */
    public static double weaponDamage(ItemStack st) {
        double sum = 0;
        ItemAttributeModifiers mods = st.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        for (ItemAttributeModifiers.Entry en : mods.modifiers()) {
            if (en.attribute().value() == Attributes.ATTACK_DAMAGE.value() && en.slot().test(EquipmentSlot.MAINHAND)
                    && en.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) sum += en.modifier().amount();
        }
        return sum;
    }

    /** Dano extra total: slot 0 inteiro, slot 3 pela metade. */
    public static double extraDamage(List<ItemStack> g) {
        double d = 0;
        if (g.size() > 0 && accepts(0, g.get(0))) d += weaponDamage(g.get(0));
        if (g.size() > 3 && !g.get(3).isEmpty()) d += weaponDamage(g.get(3)) * 0.5;
        return d;
    }

    /** Maior velocidade de mineracao (base da ferramenta) entre as equipadas; so para exibir. */
    public static float maxTierSpeed(List<ItemStack> g) {
        float m = 0F;
        for (ItemStack st : g) {
            if (st.getItem() instanceof DiggerItem di) m = Math.max(m, di.getTier().getSpeed());
        }
        return m;
    }

    // ---------- sincronizacao (strings "namespace:item|dano") ----------
    public static List<String> toSync(StandGear g) {
        List<String> out = new ArrayList<>();
        for (ItemStack st : g.s) {
            out.add(st.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(st.getItem()) + "|" + st.getDamageValue());
        }
        return out;
    }

    public static List<ItemStack> fromSync(List<String> l) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            String e = i < l.size() ? l.get(i) : "";
            ItemStack st = ItemStack.EMPTY;
            if (!e.isEmpty()) {
                int bar = e.indexOf('|');
                ResourceLocation id = ResourceLocation.tryParse(bar < 0 ? e : e.substring(0, bar));
                if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                    st = new ItemStack(BuiltInRegistries.ITEM.get(id));
                    try {
                        if (bar >= 0) st.setDamageValue(Integer.parseInt(e.substring(bar + 1)));
                    } catch (NumberFormatException ignored) { }
                }
            }
            out.add(st);
        }
        return out;
    }

    // ---------- acoes (servidor) ----------
    public static void equip(ServerPlayer p, StandGear g, String arg) {
        int inv;
        try { inv = Integer.parseInt(arg); } catch (NumberFormatException e) { return; }
        if (p.getData(com.jojomod.ModAttachments.JOJO).stand.isEmpty()) { Combat.msg(p, "no_stand"); return; }
        if (inv < 0 || inv >= 36) return;
        ItemStack st = p.getInventory().items.get(inv);
        if (st.isEmpty()) return;
        int target = -1;
        for (int i = 0; i < SLOTS; i++) if (accepts(i, st) && g.s[i].isEmpty()) { target = i; break; }
        if (target < 0) for (int i = 0; i < SLOTS; i++) if (accepts(i, st)) { target = i; break; }
        if (target < 0) { Combat.msg(p, "gear_invalid"); return; }
        ItemStack old = g.s[target];
        g.s[target] = st.copyWithCount(1);
        st.shrink(1);
        if (!old.isEmpty()) {
            if (p.getInventory().items.get(inv).isEmpty()) p.getInventory().items.set(inv, old);
            else if (!p.getInventory().add(old)) p.drop(old, false);
        }
    }

    public static void unequip(ServerPlayer p, StandGear g, String arg) {
        int slot;
        try { slot = Integer.parseInt(arg); } catch (NumberFormatException e) { return; }
        if (slot < 0 || slot >= SLOTS || g.s[slot].isEmpty()) return;
        ItemStack st = g.s[slot];
        g.s[slot] = ItemStack.EMPTY;
        if (!p.getInventory().add(st)) p.drop(st, false);
    }
}
