package com.siirio.landmark.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cave vines hanging from leaves keep the length they were given; under rock they grow as usual. */
@Mixin(GrowingPlantHeadBlock.class)
public abstract class LeafVineGrowthMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void landmark$fixedUnderLeaves(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
                                           CallbackInfo ci) {
        if (!state.is(Blocks.CAVE_VINES)) return;
        BlockPos.MutableBlockPos above = pos.mutable().move(0, 1, 0);
        while (level.getBlockState(above).is(Blocks.CAVE_VINES_PLANT)) above.move(0, 1, 0);
        if (level.getBlockState(above).is(BlockTags.LEAVES)) ci.cancel();
    }
}
