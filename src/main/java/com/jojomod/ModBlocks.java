package com.jojomod;

import com.jojomod.block.RokakakaBushBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(JojoMod.MOD_ID);

    public static final DeferredBlock<Block> ROKAKAKA_BUSH = BLOCKS.register("rokakaka_bush",
            () -> new RokakakaBushBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SWEET_BERRY_BUSH)));

    /** Minerio de Detrito Estelar (veio do espaco, como no anime). */
    public static final DeferredBlock<Block> STELLAR_DEBRIS_ORE = BLOCKS.register("stellar_debris_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE).strength(4.0F, 6.0F)
                    .requiresCorrectToolForDrops()));
}
