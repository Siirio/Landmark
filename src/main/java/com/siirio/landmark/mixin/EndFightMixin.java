package com.siirio.landmark.mixin;

import com.siirio.landmark.EndArena;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EndDragonFight.class)
public abstract class EndFightMixin {
    @Shadow
    private BlockPos portalLocation;

    @Inject(method = "spawnExitPortal", at = @At("HEAD"))
    private void landmark$fixedOrigin(boolean active, CallbackInfo ci) {
        if (portalLocation == null) portalLocation = new BlockPos(0, EndArena.BASE, 0);
    }

    /** The four crystals of a respawn stand on the wider rim. */
    @ModifyArg(method = "tryRespawn", index = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;above(I)Lnet/minecraft/core/BlockPos;"))
    private int landmark$rimHeight(int above) {
        return 3;
    }

    @ModifyArg(method = "tryRespawn", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;relative(Lnet/minecraft/core/Direction;I)Lnet/minecraft/core/BlockPos;"))
    private int landmark$rimRadius(int distance) {
        return 6;
    }

    @ModifyArg(method = "setDragonKilled", index = 0, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerLevel;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private BlockPos landmark$eggOnTheTower(BlockPos vanilla) {
        return portalLocation.offset(EndArena.EGG);
    }
}
