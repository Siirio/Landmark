package com.siirio.landmark.mixin;

import com.siirio.landmark.LandmarkBiomes;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Chunk decoration drops every biome the source cannot return, so ours must be listed as possible or neither
 * their features nor the ores inside them generate.
 */
@Mixin(BiomeSource.class)
public abstract class PossibleBiomesMixin {
    @Shadow
    @Final
    private Supplier<Set<Holder<Biome>>> possibleBiomes;

    @Unique
    private volatile Set<Holder<Biome>> landmark$all;

    /** The list ours were added to; TerraBlender swaps the source's list for a longer one as a level loads. */
    @Unique
    private volatile Set<Holder<Biome>> landmark$from;

    @Inject(method = "possibleBiomes", at = @At("RETURN"), cancellable = true)
    private void landmark$withOurs(CallbackInfoReturnable<Set<Holder<Biome>>> cir) {
        Set<Holder<Biome>> natural = cir.getReturnValue();
        Set<Holder<Biome>> all = landmark$all;
        if (landmark$from != natural) {
            all = LandmarkBiomes.withVariants((BiomeSource) (Object) this, natural);
            if (all == null) return;
            landmark$all = all;
            landmark$from = natural;
        }
        cir.setReturnValue(all);
    }

    /** Vanilla's search stays on its own biomes: it would scan its whole radius for one it never returns. */
    @Redirect(method = "findClosestBiome3d", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/BiomeSource;possibleBiomes()Ljava/util/Set;"))
    private Set<Holder<Biome>> landmark$naturalOnly(BiomeSource source) {
        return possibleBiomes.get();
    }
}
