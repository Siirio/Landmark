package com.siirio.landmark.mixin;

import com.siirio.landmark.Columns;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The ice of the ice roads never melts: a melted run cannot be raced. Both the random tick and the melt itself
 * are stopped, as weather and stream mods change one or call the other. The names are the game's own runtime ones.
 */
@Mixin(value = IceBlock.class, priority = 500)
public abstract class TrackIceMixin {
    @Inject(method = {"randomTick", "m_213898_(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"},
            at = @At("HEAD"), cancellable = true, remap = false)
    private void landmark$keepOnTick(BlockState state, ServerLevel level, BlockPos pos,
                                     net.minecraft.util.RandomSource random, CallbackInfo ci) {
        if (Columns.iceTrack(level, pos)) ci.cancel();
    }

    @Inject(method = {"melt", "m_54168_"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void landmark$keepOnMelt(BlockState state, Level level, BlockPos pos, CallbackInfo ci) {
        if (level instanceof ServerLevel server && Columns.iceTrack(server, pos)) ci.cancel();
    }
}
