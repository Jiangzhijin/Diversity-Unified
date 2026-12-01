package community.diversity.unified;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.runtime.EmiReloadManager;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;

@EmiEntrypoint
public final class UnifiedEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        var hidden = ClientHiddenItems.current();
        var ids = Set.copyOf(hidden);
        if (!ids.isEmpty()) {
            registry.removeEmiStacks(stack ->
                ids.contains(BuiltInRegistries.ITEM.getKey(stack.getItemStack().getItem())));
        }
        ClientHiddenItems.subscribe("emi", current -> {
            if (!current.equals(hidden)) EmiReloadManager.reload();
        });
    }
}
