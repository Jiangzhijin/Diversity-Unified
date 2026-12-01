package community.diversity.unified;

import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = Unified.ID)
final class RuleSync {
    private static final int MAX_ENTRIES = 20000;

    private RuleSync() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(Rules.TYPE, Rules.CODEC);
    }

    @SubscribeEvent
    public static void send(OnDatapackSyncEvent event) {
        var targets = Unified.targets();
        var serialized = new HashMap<Identifier, Identifier>();
        if (targets.size() <= MAX_ENTRIES) {
            targets.forEach((source, target) -> serialized.put(
                BuiltInRegistries.ITEM.getKey(source), BuiltInRegistries.ITEM.getKey(target)));
        }
        var payload = new Rules(serialized, approvedHides(serialized.keySet()));
        event.getRelevantPlayers().filter(player -> player.connection.hasChannel(Rules.TYPE))
            .forEach(player -> PacketDistributor.sendToPlayer(player, payload));
    }

    static List<Identifier> approvedHides(java.util.Set<Identifier> sources) {
        if (!UnifiedConfig.SPEC.isLoaded()) return List.of();
        return UnifiedConfig.APPROVED_VIEWER_HIDES.get().stream().map(Identifier::tryParse)
            .filter(java.util.Objects::nonNull).filter(sources::contains)
            .filter(id -> BuiltInRegistries.ITEM.getOptional(id).filter(item ->
                Unified.sameMaterialBehavior(item, Unified.canonical(item))).isPresent())
            .distinct().toList();
    }

    record Rules(Map<Identifier, Identifier> targets, List<Identifier> hidden) implements CustomPacketPayload {
        static final Type<Rules> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Unified.ID, "rules"));
        static final StreamCodec<ByteBuf, Rules> CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, Identifier.STREAM_CODEC, MAX_ENTRIES), Rules::targets,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ENTRIES)), Rules::hidden, Rules::new);

        @Override
        public Type<Rules> type() {
            return TYPE;
        }
    }
}
