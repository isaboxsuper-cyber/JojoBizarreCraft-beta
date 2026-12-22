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
