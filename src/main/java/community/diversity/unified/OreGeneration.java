package community.diversity.unified;

import com.mojang.logging.LogUtils;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.AbstractOreFeature;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.ScatteredOreFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import org.slf4j.Logger;

public final class OreGeneration {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Rules rules = Rules.EMPTY;

    private OreGeneration() {}

    static void initialize(RegistryAccess registries) {
        if (!UnifiedConfig.enabled(UnifiedConfig.REDUCE_ORE_GENERATION)) {
            clear();
            return;
        }
        rules = new Rules(RuleEngine.build(registries.lookupOrThrow(Registries.ITEM), true),
            Set.copyOf(UnifiedConfig.ORE_DIMENSIONS.get()), Set.copyOf(UnifiedConfig.GENERATION_HOSTS.get()),
            RuleEngine.assignments(UnifiedConfig.ORE_HOSTS.get(), "oreHosts"), ConcurrentHashMap.newKeySet());
        LOGGER.info("Ore generation suppression enabled for dimensions {} and hosts {}; {} ore mappings",
            rules.dimensions(), rules.hosts(), rules.targets().size());
    }

    static void clear() {
        rules = Rules.EMPTY;
    }

    public static boolean shouldSkip(PlacedFeature placed, WorldGenLevel level, BlockPos origin) {
        var active = rules;
        if (active.targets().isEmpty() || !active.dimensions().contains(level.getLevel().dimension().identifier().toString())) {
            return false;
        }
        var feature = placed.feature().value();
        if (feature.getClass() != OreFeature.class && feature.getClass() != ScatteredOreFeature.class) return false;
        var ore = (AbstractOreFeature) feature;
        if (ore.targetStates().isEmpty()) return false;
        var biome = level.getBiome(origin).value();
        var id = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE).getResourceKey(placed);
        if (id.isEmpty()) return false;

        for (var replacement : ore.targetStates()) {
            Item item = replacement.state().getBlock().asItem();
            Item target = active.targets().get(item);
            if (target == null) return false;
            String sourceId = BuiltInRegistries.ITEM.getKey(item).toString();
            String host = RuleEngine.oreHost(sourceId, "", active.overrides().get(sourceId));
            // Only unprefixed ores already classified by the rule engine reach this point.
            if (host == null) host = "stone";
            if (!active.hosts().contains(host.split("/", 2)[0])) return false;
            boolean retained = biome.getGenerationSettings().features().stream()
                .filter(step -> step.stream().anyMatch(holder -> holder.value() == placed))
                .flatMap(step -> step.stream())
                .map(holder -> holder.value().feature().value())
                .filter(candidate -> candidate.getClass() == feature.getClass())
                .map(AbstractOreFeature.class::cast)
                .flatMap(candidate -> candidate.targetStates().stream())
                .anyMatch(candidate -> candidate.state().getBlock().asItem() == target
                    && sameHostRule(candidate.target(), replacement.target()));
            if (!retained) return false;
        }
        if (active.reported().add(id.get().identifier().toString())) {
            LOGGER.info("Suppressed duplicate ore feature {} while retaining a matching host and target in the biome", id.get().identifier());
        }
        return true;
    }

    private static boolean sameHostRule(RuleTest first, RuleTest second) {
        if (first == second) return true;
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        var encoded = RuleTest.CODEC.encodeStart(ops, first).result();
        return encoded.isPresent() && encoded.equals(RuleTest.CODEC.encodeStart(ops, second).result());
    }

    private record Rules(Map<Item, Item> targets, Set<String> dimensions, Set<String> hosts,
        Map<String, String> overrides, Set<String> reported) {
        private static final Rules EMPTY = new Rules(Map.of(), Set.of(), Set.of(), Map.of(), Set.of());
    }
}
