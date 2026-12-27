package com.siirio.landmark;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.InterModComms;
import net.minecraftforge.fml.ModList;

/**
 * TreeChop carves a chopped block out of the model of what stood there, which only a full block has: a chopped stair,
 * slab, wall, fence or trapdoor shows holes. The wood shapes therefore take no chops, which pass on to the nearest
 * full log, and only fall with the tree. TreeChop is optional, so its interface is implemented by proxy.
 */
final class TreeChopShapes {
    private TreeChopShapes() {
    }

    static void send(Collection<Block> shapes) {
        if (!ModList.get().isLoaded("treechop")) return;
        InterModComms.sendTo("treechop", "getTreeChopAPI", () -> (Consumer<Object>) api -> register(api, shapes));
    }

    private static void register(Object api, Collection<Block> shapes) {
        try {
            Class<?> behavior = Class.forName("ht.treechop.api.ITreeChopBlockBehavior");
            Class<?> choppable = Class.forName("ht.treechop.api.IChoppableBlock");
            Set<Block> own = new HashSet<>(shapes);
            InvocationHandler handler = (proxy, method, args) -> switch (method.getName()) {
                // a cluster with no full log left is no tree: it breaks like any other block
                case "isChoppable" -> holdsOn((BlockGetter) args[0], (BlockPos) args[1], own);
                case "getNumChops", "getMaxNumChops" -> 0;
                case "getSupportFactor" -> 1.0;
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                case "toString" -> "Landmark wood shapes";
                default -> null;
            };
            Object shape = Proxy.newProxyInstance(choppable.getClassLoader(), new Class<?>[]{choppable}, handler);
            var register = Class.forName("ht.treechop.api.TreeChopAPI")
                    .getMethod("registerChoppableBlockBehavior", Block.class, behavior);
            for (Block block : own) register.invoke(api, block, shape);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("TreeChop's API is not the one Landmark knows", e);
        }
    }

    /** Whether a full log touches these shapes, directly or through more of them. */
    private static boolean holdsOn(BlockGetter level, BlockPos from, Set<Block> shapes) {
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        open.add(from.immutable());
        seen.add(from.immutable());
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            for (BlockPos next : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                BlockState state = level.getBlockState(next);
                boolean shape = shapes.contains(state.getBlock());
                if (!shape && (state.is(BlockTags.LOGS) || state.is(Blocks.MUSHROOM_STEM))) return true;
                if (shape && seen.add(next.immutable())) open.add(next.immutable());
            }
        }
        return false;
    }
}
