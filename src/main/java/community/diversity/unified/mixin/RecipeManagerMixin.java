package community.diversity.unified.mixin;

import community.diversity.unified.RecipeRewriter;
import community.diversity.unified.Unified;
import java.util.Collection;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RecipeManager.class)
abstract class RecipeManagerMixin {
    @Shadow @Final @Mutable private RecipeMap recipes;
    @Shadow @Final @Mutable private Collection<RecipeHolder<?>> learnableRecipes;
    @Unique private HolderLookup.Provider diversityUnified$registries;
    @Unique private Collection<RecipeHolder<?>> diversityUnified$originals;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void diversityUnified$captureRecipes(HolderLookup.Provider registries, CallbackInfo ci) {
        diversityUnified$registries = registries;
        diversityUnified$originals = recipes.values();
    }

    @Inject(method = "finalizeRecipeLoading", at = @At("HEAD"))
    private void diversityUnified$rewrite(FeatureFlagSet features, CallbackInfo ci) {
        if (!Unified.hasServerRules()) return;
        var updated = RecipeRewriter.rewrite(diversityUnified$originals, diversityUnified$registries, features);
        recipes = RecipeMap.createClient(updated);
        learnableRecipes = updated.stream().filter(recipe -> !recipe.value().isSpecial()).toList();
    }
}
