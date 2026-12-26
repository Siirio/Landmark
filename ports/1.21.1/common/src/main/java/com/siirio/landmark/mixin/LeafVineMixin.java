package com.siirio.landmark.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla cave vines need a solid face above and fall off leaves. Leaves hold them here, so a crown keeps its
 * strands until the leaf they hang from is gone.
 */
@Mixin(GrowingPlantBlock.class)
public abstract class LeafVineMixin {
    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
    private void landmark$leavesHold(BlockState state, LevelReader level, BlockPos pos,
                                     CallbackInfoReturnable<Boolean> cir) {
        if ((state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT))
                && level.getBlockState(pos.above()).is(BlockTags.LEAVES)) {
            cir.setReturnValue(true);
        }
    }
}
