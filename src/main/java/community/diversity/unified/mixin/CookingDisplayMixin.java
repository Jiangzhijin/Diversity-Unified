package community.diversity.unified.mixin;

import community.diversity.unified.Unified;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmokingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(AbstractCookingRecipe.class)
abstract class CookingDisplayMixin {
    @ModifyArg(method = "display", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/crafting/display/SlotDisplay$ItemStackSlotDisplay;<init>(Lnet/minecraft/world/item/ItemStackTemplate;)V"))
    private ItemStackTemplate diversityUnified$normalizeDisplay(ItemStackTemplate template) {
        var type = ((AbstractCookingRecipe) (Object) this).getClass();
        if (type == SmeltingRecipe.class || type == BlastingRecipe.class
            || type == SmokingRecipe.class || type == CampfireCookingRecipe.class) {
            return Unified.normalizeTemplate(template);
        }
        return template;
    }
}
