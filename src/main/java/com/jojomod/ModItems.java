package com.jojomod;

import com.jojomod.item.AjaMaskItem;
import com.jojomod.item.AjaStoneItem;
import com.jojomod.item.WoodenStakeItem;
import com.jojomod.item.BloodVialItem;
import com.jojomod.item.VampireKnifeItem;
import com.jojomod.item.RokakakaItem;
import com.jojomod.item.StandArrowItem;
import com.jojomod.item.StoneMaskItem;
import com.jojomod.item.SunscreenItem;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JojoMod.MOD_ID);

    public static final DeferredItem<Item> STAND_ARROW = ITEMS.register("stand_arrow",
            () -> new StandArrowItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    public static final DeferredItem<Item> DIO_KNIFE = ITEMS.register("dio_knife",
            () -> new com.jojomod.item.DioKnifeItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<Item> STELLAR_DEBRIS = ITEMS.register("stellar_debris",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> ARROWHEAD = ITEMS.register("arrowhead",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> ARROW_FRAGMENT = ITEMS.register("arrow_fragment",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> STELLAR_DEBRIS_ORE = ITEMS.register("stellar_debris_ore",
            () -> new net.minecraft.world.item.BlockItem(ModBlocks.STELLAR_DEBRIS_ORE.get(), new Item.Properties()));

    /** Chapeu do Zeppeli: preto com faixa quadriculada (cores mudam pelo craft de chapeus). */
    public static final DeferredItem<Item> ZEPPELI_HAT = ITEMS.register("zeppeli_hat",
            () -> new com.jojomod.item.HatItem(new Item.Properties().stacksTo(1), 0x1D1D21, 0xFFFFFF));
    static { com.jojomod.item.HatItem.define(ZEPPELI_HAT, null); }

    public static final DeferredItem<Item> STONE_MASK = ITEMS.register("stone_mask",
            () -> new StoneMaskItem(new Item.Properties().durability(5).rarity(Rarity.EPIC)));

    public static final DeferredItem<Item> AJA_MASK = ITEMS.register("aja_mask",
            () -> new AjaMaskItem(new Item.Properties().durability(5).rarity(Rarity.EPIC)));

    public static final DeferredItem<Item> WOODEN_STAKE = ITEMS.register("wooden_stake",
            () -> new WoodenStakeItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<Item> VAMPIRE_KNIFE = ITEMS.register("vampire_knife",
            () -> new VampireKnifeItem(new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<Item> BLOOD_VIAL = ITEMS.register("blood_vial",
            () -> new BloodVialItem(new Item.Properties().stacksTo(16)));

    public static final DeferredItem<Item> RED_STONE_OF_AJA = ITEMS.register("red_stone_of_aja",
            () -> new AjaStoneItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final DeferredItem<Item> SUNSCREEN = ITEMS.register("sunscreen",
            () -> new SunscreenItem(new Item.Properties().stacksTo(16)));

    public static final DeferredItem<Item> ROKAKAKA = ITEMS.register("rokakaka",
            () -> new RokakakaItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)
                    .food(new FoodProperties.Builder().nutrition(0).saturationModifier(0.0F).alwaysEdible().build())));

    public static final DeferredItem<Item> ZEPPELI_SPAWN_EGG = ITEMS.register("zeppeli_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.ZEPPELI, 0x2B2B3A, 0xD4AF37, new Item.Properties()));
}
