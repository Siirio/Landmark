package com.siirio.landmark;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.InterModComms;
import net.minecraftforge.fml.ModList;

/**
 * TreeChop draws a chopped block from the stripped form of what stood there. A carved stair, slab, wall, fence or
 * trapdoor model has faces missing, so the wood shapes name their full stripped log as that form: they shrink like
 * any log and stay closed on every side. TreeChop is optional, so its interface is implemented by proxy.
 */
final class TreeChopShapes {
    private TreeChopShapes() {
    }

    static void send(Map<Block, BlockState> stripped) {
        if (!ModList.get().isLoaded("treechop")) return;
        InterModComms.sendTo("treechop", "getTreeChopAPI", () -> (Consumer<Object>) api -> register(api, stripped));
    }

    private static void register(Object api, Map<Block, BlockState> stripped) {
        try {
            Class<?> behavior = Class.forName("ht.treechop.api.ITreeChopBlockBehavior");
            Class<?> strippable = Class.forName("ht.treechop.api.IStrippableBlock");
            var register = Class.forName("ht.treechop.api.TreeChopAPI")
                    .getMethod("registerChoppableBlockBehavior", Block.class, behavior);
            for (var shape : stripped.entrySet()) {
                BlockState log = shape.getValue();
                InvocationHandler handler = (proxy, method, args) -> switch (method.getName()) {
                    case "getStrippedState" -> log;
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "Landmark wood shape";
                    default -> null;
                };
                register.invoke(api, shape.getKey(),
                        Proxy.newProxyInstance(strippable.getClassLoader(), new Class<?>[]{strippable}, handler));
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("TreeChop's API is not the one Landmark knows", e);
        }
    }
}
