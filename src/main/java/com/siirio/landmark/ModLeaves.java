package com.siirio.landmark;

import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Leaves for other mods' trees that had none of their own: their crowns wear that mod's texture. */
final class ModLeaves {
    private ModLeaves() {
    }

    static void register(DeferredRegister<Block> blocks, DeferredRegister<Item> items) {
        for (List<String> leaf : List.of(
                List.of("pewen_needles", "block.alexscaves.pewen_pines"),
                List.of("thornwood_twigs", "block.alexscaves.thornwood_branch"),
                List.of("cerebrage_leaves", "item.netherexp.cerebrage"))) {
            RegistryObject<Block> block = blocks.register(leaf.get(0), () -> new Named(leaf.get(1)));
            items.register(leaf.get(0), () -> new BlockItem(block.get(), new Item.Properties()));
        }
    }

    /** Carries the name the other mod already translates. */
    private static final class Named extends LeavesBlock {
        private final String name;

        Named(String name) {
            super(BlockBehaviour.Properties.copy(Blocks.OAK_LEAVES));
            this.name = name;
        }

        @Override
        public String getDescriptionId() {
            return name;
        }
    }
}
