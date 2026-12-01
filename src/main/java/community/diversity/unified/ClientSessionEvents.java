package community.diversity.unified;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = Unified.ID, value = Dist.CLIENT)
final class ClientSessionEvents {
    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientHiddenItems.update(java.util.List.of());
        var connection = event.getConnection();
        if (connection == null || !connection.isMemoryConnection()) Unified.clearClientTargets();
    }
}
