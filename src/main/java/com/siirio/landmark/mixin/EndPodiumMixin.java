package com.siirio.landmark.mixin;

import com.siirio.landmark.EndArena;
import net.minecraft.world.level.levelgen.feature.EndPodiumFeature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EndPodiumFeature.class)
public abstract class EndPodiumMixin {
    @Shadow
    @Final
    private boolean active;

    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void landmark$rootedPortal(FeaturePlaceContext<NoneFeatureConfiguration> context,
                                       CallbackInfoReturnable<Boolean> cir) {
        EndArena.placePortal(context.level(), context.origin(), active);
        cir.setReturnValue(true);
    }
}
