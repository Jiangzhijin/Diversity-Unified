package community.diversity.unified;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(modid = Unified.ID, value = Dist.CLIENT)
final class ClientRules {
    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(RuleSync.Rules.TYPE, (payload, context) -> {
            var items = new HashMap<Item, Item>();
            payload.targets().forEach((source, target) -> BuiltInRegistries.ITEM.getOptional(source)
                .ifPresent(item -> BuiltInRegistries.ITEM.getOptional(target)
                    .ifPresent(canonical -> items.put(item, canonical))));
            Unified.acceptRemoteTargets(Map.copyOf(items));
            ClientHiddenItems.update(payload.hidden());
        });
    }
}
