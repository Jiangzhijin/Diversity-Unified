package community.diversity.unified;

import java.util.List;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.ModConfigSpec;

final class UnifiedConfig {
    static final List<String> DEFAULT_PRIORITIES = List.of(
        "minecraft", "mekanism", "energizedpower", "tinkers2", "occultism");

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    static final ModConfigSpec.ConfigValue<List<? extends String>> MOD_PRIORITIES = BUILDER
        .comment("Preferred mod IDs, most preferred first. Unlisted mods are sorted by item ID.")
        .defineListAllowEmpty("modPriorities", DEFAULT_PRIORITIES, () -> "minecraft",
            value -> value instanceof String id && Identifier.tryParse(id + ":item") != null);
    static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORED_ITEMS = BUILDER
        .comment("Exact item IDs to exclude from all unification groups.")
        .defineListAllowEmpty("ignoredItems", List.<String>of(), () -> "minecraft:air", UnifiedConfig::isId);
    static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORED_TAGS = BUILDER
        .comment("Exact tag IDs to ignore, without a leading #. Items may still qualify through another tag.")
        .defineListAllowEmpty("ignoredTags", List.<String>of(), () -> "c:ores/iron", UnifiedConfig::isId);
    static final ModConfigSpec.BooleanValue REPLACE_ORE_BLOCKS = BUILDER
        .comment("Allow items in c:ores tags to be unified, including ores dropped with Silk Touch.")
        .define("replaceOreBlocks", false);
    static final ModConfigSpec.BooleanValue DEBUG_LOG = BUILDER
        .comment("Log each effective mapping after tags are loaded.")
        .define("debugLog", false);
    static final ModConfigSpec SPEC = BUILDER.build();

    private static boolean isId(Object value) {
        return value instanceof String id && id.indexOf(':') > 0 && Identifier.tryParse(id) != null;
    }
}
