package community.diversity.unified.mixin;

import community.diversity.unified.OreGeneration;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlacedFeature.class)
abstract class PlacedFeatureMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void diversityUnified$skipDuplicateOre(WorldGenLevel level, ChunkGenerator generator,
        RandomSource random, BlockPos origin, CallbackInfoReturnable<Boolean> result) {
        if (OreGeneration.shouldSkip((PlacedFeature) (Object) this, level, origin)) result.setReturnValue(false);
    }
}
