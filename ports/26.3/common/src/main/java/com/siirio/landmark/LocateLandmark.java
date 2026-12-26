package com.siirio.landmark;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** /locate landmark: most landmarks share one biome, so /locate biome cannot tell them apart. */
final class LocateLandmark {
    private LocateLandmark() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("locate").requires(source -> source.hasPermission(2))
                .then(Commands.literal("landmark").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                LandmarkBiomes.landmarkNames(context.getSource().getLevel()), builder))
                        .executes(context -> locate(context.getSource(),
                                StringArgumentType.getString(context, "name"))))));
    }

    /** The search can take long, so it runs beside the server and answers when it is done. */
    private static int locate(CommandSourceStack source, String name) {
        BlockPos from = BlockPos.containing(source.getPosition());
        ServerLevel level = source.getLevel();
        MinecraftServer server = source.getServer();
        source.sendSuccess(() -> Component.translatable("commands.landmark.locate.searching", name), false);
        Thread search = new Thread(() -> {
            BlockPos at = LandmarkBiomes.nearestLandmark(level, name, from);
            server.execute(() -> answer(source, name, from, at));
        }, "landmark-locate");
        search.setDaemon(true);
        search.start();
        return 1;
    }

    private static void answer(CommandSourceStack source, String name, BlockPos from, BlockPos at) {
        if (at == null) {
            source.sendFailure(Component.translatable("commands.locate.biome.not_found", name));
            return;
        }
        int distance = (int) Math.hypot(at.getX() - from.getX(), at.getZ() - from.getZ());
        Component coordinates = ComponentUtils.wrapInSquareBrackets(
                Component.translatable("chat.coordinates", at.getX(), at.getY(), at.getZ()))
                .withStyle(style -> style.withColor(ChatFormatting.GREEN).withClickEvent(new ClickEvent(
                        ClickEvent.Action.SUGGEST_COMMAND,
                        "/tp @s " + at.getX() + " " + at.getY() + " " + at.getZ())));
        source.sendSuccess(() -> Component.translatable("commands.locate.biome.success", name, coordinates, distance),
                false);
    }
}
