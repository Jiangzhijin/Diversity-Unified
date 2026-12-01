package community.diversity.unified.mixin;

import community.diversity.unified.OreGeneration;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FeaturePlacer.class)
abstract class FeaturePlacerMixin {
    @Shadow @Final private WorldGenLevel level;

    @Inject(method = "placeWithBiomeCheck", at = @At("HEAD"), cancellable = true)
    private void diversityUnified$skipDuplicateOre(PlacedFeature feature, RandomSource random,
        BlockPos origin, CallbackInfoReturnable<Boolean> result) {
        if (OreGeneration.shouldSkip(feature, level, origin)) result.setReturnValue(false);
    }
}
