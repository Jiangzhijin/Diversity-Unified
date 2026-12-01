package community.diversity.unified.mixin;

import community.diversity.unified.Unified;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ShapedRecipe.class, ShapelessRecipe.class})
abstract class CraftingOutputMixin {
    @Inject(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;)Lnet/minecraft/world/item/ItemStack;",
        at = @At("RETURN"), cancellable = true)
    private void diversityUnified$normalizeResult(CallbackInfoReturnable<ItemStack> result) {
        var stack = result.getReturnValue();
        var normalized = Unified.normalize(stack);
        if (normalized != stack) result.setReturnValue(normalized);
    }

    @ModifyArg(method = "display", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/crafting/display/SlotDisplay$ItemStackSlotDisplay;<init>(Lnet/minecraft/world/item/ItemStackTemplate;)V"))
    private ItemStackTemplate diversityUnified$normalizeDisplay(ItemStackTemplate template) {
        return Unified.normalizeTemplate(template);
    }
}
