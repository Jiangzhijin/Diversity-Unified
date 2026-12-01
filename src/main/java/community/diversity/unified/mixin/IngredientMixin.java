package community.diversity.unified.mixin;

import community.diversity.unified.Unified;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Ingredient.class)
abstract class IngredientMixin {
    @Inject(method = "test(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"), cancellable = true)
    private void matchStack(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue() && !stack.isEmpty() && stack.getComponentsPatch().isEmpty()) {
            widen(stack.getItem(), result);
        }
    }

    @Inject(method = "acceptsItem(Lnet/minecraft/core/Holder;)Z", at = @At("RETURN"), cancellable = true)
    private void matchHolder(Holder<Item> holder, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue()) widen(holder.value(), result);
    }

    private void widen(Item input, CallbackInfoReturnable<Boolean> result) {
        var ingredient = (Ingredient) (Object) this;
        if (ingredient.isCustom()) return;
        Item canonical = Unified.canonical(input);
        if (ingredient.items().anyMatch(item -> item.value() != input && Unified.canonical(item.value()) == canonical)) {
            result.setReturnValue(true);
        }
    }
}
