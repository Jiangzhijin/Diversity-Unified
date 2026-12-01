package community.diversity.unified;

import me.shedaniel.rei.api.client.entry.filtering.base.BasicFilteringRule;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.forge.REIPluginClient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

@REIPluginClient
public final class UnifiedReiPlugin implements REIClientPlugin {
    @Override
    public void registerBasicEntryFiltering(BasicFilteringRule<?> rule) {
        var update = rule.hide(() -> EntryIngredients.ofItemStacks(ClientHiddenItems.current().stream()
            .flatMap(id -> BuiltInRegistries.ITEM.getOptional(id).stream())
            .map(ItemStack::new).toList()));
        ClientHiddenItems.subscribe("rei", ignored -> update.markDirty());
    }
}
