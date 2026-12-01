package community.diversity.unified;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Discovered by JEI only when its optional API is present. */
@JeiPlugin
public final class UnifiedJeiPlugin implements IModPlugin {
    private final List<ItemStack> removed = new ArrayList<>();

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(Unified.ID, "materials");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        var manager = runtime.getIngredientManager();
        ClientHiddenItems.subscribe("jei", ids -> {
            var requested = new HashSet<>(ids);
            var restore = removed.stream().filter(stack -> !requested.contains(
                BuiltInRegistries.ITEM.getKey(stack.getItem()))).toList();
            if (!restore.isEmpty()) {
                manager.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, restore);
                removed.removeAll(restore);
            }
            var hide = manager.getAllItemStacks().stream()
                .filter(stack -> requested.contains(BuiltInRegistries.ITEM.getKey(stack.getItem())))
                .map(ItemStack::copy).toList();
            if (!hide.isEmpty()) {
                manager.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hide);
                removed.addAll(hide);
            }
        });
    }

    @Override
    public void onRuntimeUnavailable() {
        ClientHiddenItems.subscribe("jei", null);
        removed.clear();
    }
}
