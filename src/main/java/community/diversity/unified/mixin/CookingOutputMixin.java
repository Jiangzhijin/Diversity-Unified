package community.diversity.unified.mixin;

import community.diversity.unified.Unified;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SingleItemRecipe.class)
abstract class CookingOutputMixin {
    @Unique
    private boolean diversityUnified$isVanillaCooking() {
        var recipe = (SingleItemRecipe) (Object) this;
        return recipe.getClass() == SmeltingRecipe.class || recipe.getClass() == BlastingRecipe.class
            || recipe.getClass() == SmokingRecipe.class || recipe.getClass() == CampfireCookingRecipe.class;
    }

    @Inject(method = "assemble(Lnet/minecraft/world/item/crafting/SingleRecipeInput;)Lnet/minecraft/world/item/ItemStack;",
        at = @At("RETURN"), cancellable = true)
    private void diversityUnified$normalizeResult(CallbackInfoReturnable<ItemStack> result) {
        if (!diversityUnified$isVanillaCooking()) return;
        var stack = result.getReturnValue();
        var normalized = Unified.normalize(stack);
        if (normalized != stack) result.setReturnValue(normalized);
    }
}
