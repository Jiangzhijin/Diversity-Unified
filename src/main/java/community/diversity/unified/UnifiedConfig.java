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
    static final List<String> DEFAULT_TAGS = List.of(
        "c:ingots/*", "c:nuggets/*", "c:raw_materials/*", "c:dusts/*", "c:plates/*",
        "c:gears/*", "c:rods/*", "c:wires/*", "c:gems/*", "c:ores/*", "c:storage_blocks/*");
    static final ModConfigSpec.ConfigValue<List<? extends String>> MATERIAL_TAGS = strings(
        "materialTags", DEFAULT_TAGS, "c:ingots/*", "Tag IDs to process. Asterisks match any text.");
    static final ModConfigSpec.ConfigValue<List<? extends String>> PRIORITY_OVERRIDES = strings(
        "priorityOverrides", List.of(), "c:ingots/tin=mekanism:tin_ingot",
        "Use tag=item_id or tag=mod_id. Holders still have to belong to the same material and stone group.");
    static final ModConfigSpec.ConfigValue<List<? extends String>> ORE_HOSTS = strings(
        "oreHosts", List.of(), "example:tin_ore=granite",
        "Explicit ore item ID to host assignments. Use the same host name for equivalent stone variants.");
    static final ModConfigSpec.BooleanValue RECIPE_SUBSTITUTION = BUILDER.define("recipeSubstitution", true);
    static final ModConfigSpec.BooleanValue OUTPUT_UNIFICATION = BUILDER.define("outputUnification", true);
    static final ModConfigSpec.BooleanValue INVENTORY_UNIFICATION = BUILDER.define("inventoryUnification", true);

    static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORED_RECIPES = strings(
        "ignoredRecipes", List.of(), "example:tin_ingot", "Recipe IDs or wildcard patterns to leave unchanged.");
    static final ModConfigSpec.BooleanValue DEDUPLICATE_RECIPES = BUILDER
        .comment("Remove identical rewritten recipes when the removed ID is not used by an advancement.")
        .define("deduplicateRecipes", false);
    static final ModConfigSpec.ConfigValue<List<? extends String>> IGNORED_LOOT_TABLES = strings(
        "ignoredLootTables", List.of(), "example:chests/treasure", "Exact loot table IDs to leave unchanged.");
    static final ModConfigSpec.BooleanValue REDUCE_ORE_GENERATION = BUILDER
        .comment("Suppress eligible duplicate standard ore features in newly generated chunks.")
        .define("reduceOreGeneration", false);
    static final ModConfigSpec.ConfigValue<List<? extends String>> ORE_DIMENSIONS = strings(
        "oreDimensions", List.of("minecraft:overworld"), "minecraft:overworld", "Exact dimension IDs for ore suppression.");
    static final ModConfigSpec.ConfigValue<List<? extends String>> GENERATION_HOSTS = strings(
        "generationHosts", List.of("stone", "deepslate"), "stone", "Exact host names eligible for ore suppression.");
    static final ModConfigSpec.ConfigValue<List<? extends String>> APPROVED_VIEWER_HIDES = strings(
        "approvedViewerHides", List.of(), "example:tin_ingot",
        "Exact source item IDs confirmed safe to hide after checking recipes, quests and scripts.");
    static final ModConfigSpec.ConfigValue<List<? extends String>> MACHINE_SERIALIZERS = strings(
        "additionalMachineSerializers", List.of(), "create:crushing",
        "Opt-in serializer IDs with item outputs in results/outputs arrays. Fluid and unknown fields are preserved.");
    static final ModConfigSpec SPEC = BUILDER.build();

    private static ModConfigSpec.ConfigValue<List<? extends String>> strings(
        String name, List<String> defaults, String example, String comment) {
        return BUILDER.comment(comment).defineListAllowEmpty(name, defaults, () -> example,
            value -> value instanceof String text && !text.isBlank());
    }

    static boolean enabled(ModConfigSpec.BooleanValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    private static boolean isId(Object value) {
        return value instanceof String id && id.indexOf(':') > 0 && Identifier.tryParse(id) != null;
    }
}
