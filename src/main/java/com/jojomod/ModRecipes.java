package com.jojomod;

import com.jojomod.item.BloodItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Receitas especiais do mod. */
public class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, JojoMod.MOD_ID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MaskSwapRecipe>> MASK_SWAP =
            SERIALIZERS.register("mask_swap", () -> new SimpleCraftingRecipeSerializer<>(MaskSwapRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<HatDyeRecipe>> HAT_DYE =
            SERIALIZERS.register("hat_dye", () -> new SimpleCraftingRecipeSerializer<>(HatDyeRecipe::new));

    /**
     * Craft de chapeus: 1 la (cor do feltro) + 1 corante (cor da faixa) + 1 linha (+ ingrediente extra do chapeu,
     * se houver). Trocar la/corante muda as cores do chapeu resultante.
     */
    public static class HatDyeRecipe extends CustomRecipe {
        public HatDyeRecipe(CraftingBookCategory cat) {
            super(cat);
        }

        private static net.minecraft.world.item.DyeColor woolColor(ItemStack s) {
            for (net.minecraft.world.item.DyeColor c : net.minecraft.world.item.DyeColor.values()) {
                if (s.is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        net.minecraft.resources.ResourceLocation.withDefaultNamespace(c.getName() + "_wool")))) return c;
            }
            return null;
        }

        /** Retorna {hat, wool stack, dye stack} ou null se a grade nao for um chapeu valido. */
        private static Object[] parse(CraftingInput in) {
            ItemStack wool = ItemStack.EMPTY, dye = ItemStack.EMPTY, string = ItemStack.EMPTY;
            java.util.List<ItemStack> others = new java.util.ArrayList<>();
            for (int i = 0; i < in.size(); i++) {
                ItemStack s = in.getItem(i);
                if (s.isEmpty()) continue;
                if (woolColor(s) != null && wool.isEmpty()) wool = s;
                else if (s.getItem() instanceof net.minecraft.world.item.DyeItem && dye.isEmpty()) dye = s;
                else if (s.is(net.minecraft.world.item.Items.STRING) && string.isEmpty()) string = s;
                else others.add(s);
            }
            if (wool.isEmpty() || dye.isEmpty() || string.isEmpty()) return null;
            for (com.jojomod.item.HatItem.Def def : com.jojomod.item.HatItem.DEFS) {
                boolean needExtra = def.extra() != null;
                if (needExtra ? (others.size() == 1 && others.get(0).is(def.extra().get())) : others.isEmpty()) {
                    return new Object[] {def.hat().get(), wool, dye};
                }
            }
            return null;
        }

        @Override
        public boolean matches(CraftingInput in, Level level) {
            return parse(in) != null;
        }

        @Override
        public ItemStack assemble(CraftingInput in, HolderLookup.Provider reg) {
            Object[] p = parse(in);
            if (p == null) return ItemStack.EMPTY;
            ItemStack out = new ItemStack((net.minecraft.world.item.Item) p[0]);
            int felt = woolColor((ItemStack) p[1]).getTextureDiffuseColor() & 0xFFFFFF;
            int band = ((net.minecraft.world.item.DyeItem) ((ItemStack) p[2]).getItem()).getDyeColor().getTextureDiffuseColor() & 0xFFFFFF;
            com.jojomod.item.HatItem.setColors(out, felt, band);
            return out;
        }

        @Override
        public boolean canCraftInDimensions(int w, int h) {
            return w * h >= 3;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return HAT_DYE.get();
        }
    }

    /**
     * Mascara de Pedra -> Mascara de Aja, e Mascara de Aja -> Mascara de Pedra (devolvendo a Pedra Vermelha se
     * estiver encaixada). A durabilidade (dano) e sempre mantida, para nao dar para "resetar" a mascara.
     */
    public static class MaskSwapRecipe extends CustomRecipe {
        public MaskSwapRecipe(CraftingBookCategory cat) {
            super(cat);
        }

        private static ItemStack only(CraftingInput in) {
            ItemStack found = ItemStack.EMPTY;
            for (int i = 0; i < in.size(); i++) {
                ItemStack s = in.getItem(i);
                if (s.isEmpty()) continue;
                if (!found.isEmpty()) return ItemStack.EMPTY;
                found = s;
            }
            return found;
        }

        @Override
        public boolean matches(CraftingInput in, Level level) {
            ItemStack s = only(in);
            return s.is(ModItems.STONE_MASK.get()) || s.is(ModItems.AJA_MASK.get());
        }

        @Override
        public ItemStack assemble(CraftingInput in, HolderLookup.Provider reg) {
            ItemStack s = only(in);
            ItemStack out = new ItemStack(s.is(ModItems.STONE_MASK.get()) ? ModItems.AJA_MASK.get() : ModItems.STONE_MASK.get());
            out.setDamageValue(s.getDamageValue());
            BloodItems.setState(out, BloodItems.NORMAL);
            return out;
        }

        @Override
        public NonNullList<ItemStack> getRemainingItems(CraftingInput in) {
            NonNullList<ItemStack> rem = NonNullList.withSize(in.size(), ItemStack.EMPTY);
            for (int i = 0; i < in.size(); i++) {
                ItemStack s = in.getItem(i);
                if (s.is(ModItems.AJA_MASK.get()) && BloodItems.state(s) == BloodItems.AJA) {
                    rem.set(i, new ItemStack(ModItems.RED_STONE_OF_AJA.get()));
                }
            }
            return rem;
        }

        @Override
        public boolean canCraftInDimensions(int w, int h) {
            return w * h >= 1;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return MASK_SWAP.get();
        }
    }
}
