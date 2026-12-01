package community.diversity.unified.mixin;

import community.diversity.unified.Unified;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStackTemplate.class)
abstract class StackTemplateMixin {
    @Inject(method = "create", at = @At("RETURN"), cancellable = true)
    private void normalizeResult(CallbackInfoReturnable<ItemStack> result) {
        var stack = result.getReturnValue();
        var canonical = Unified.normalize(stack);
        if (canonical != stack) result.setReturnValue(canonical);
    }
}
