package com.siirio.landmark.mixin;

import com.siirio.landmark.EndArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.boss.enderdragon.phases.DragonLandingPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(DragonLandingPhase.class)
public abstract class LandingPhaseMixin {
    /** The heightmap at 0,0 ends on the tower's stem; the dragon perches on the tower's top instead. */
    @ModifyArg(method = "doServerTick", index = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/Vec3;atBottomCenterOf(Lnet/minecraft/core/Vec3i;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3i landmark$perchOnTheTower(Vec3i ground) {
        if (ground.getY() != EndArena.STEM_TOP) return ground;
        return new BlockPos(0, EndArena.BASE, 0).offset(EndArena.EGG);
    }
}
