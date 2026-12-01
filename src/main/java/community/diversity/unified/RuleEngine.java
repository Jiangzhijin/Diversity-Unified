package community.diversity.unified;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

final class RuleEngine {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Pattern HOST_NAME = Pattern.compile("[a-z0-9_./-]+");
    private static final List<String> HOSTS = List.of("end_stone", "blackstone", "deepslate", "nether",
        "granite", "diorite", "andesite", "tuff", "slate", "sand", "basalt", "stone", "end");
    private static final List<String> GRADES = List.of("poor", "dense", "rich", "small", "large");

    private RuleEngine() {}

    static Map<Item, Item> build(HolderLookup.RegistryLookup<Item> registry) {
        return build(registry, false);
    }

    static Map<Item, Item> build(HolderLookup.RegistryLookup<Item> registry, boolean worldgen) {
        boolean loaded = UnifiedConfig.SPEC.isLoaded();
        boolean debug = loaded && UnifiedConfig.DEBUG_LOG.get();
        var selectors = (loaded ? UnifiedConfig.MATERIAL_TAGS.get() : UnifiedConfig.DEFAULT_TAGS).stream()
            .map(RuleEngine::glob).toList();
        var priorities = loaded ? UnifiedConfig.MOD_PRIORITIES.get() : UnifiedConfig.DEFAULT_PRIORITIES;
        var ignoredItems = loaded ? Set.copyOf(UnifiedConfig.IGNORED_ITEMS.get()) : Set.<String>of();
        var ignoredTags = loaded ? Set.copyOf(UnifiedConfig.IGNORED_TAGS.get()) : Set.<String>of();
        var overrides = assignments(loaded ? UnifiedConfig.PRIORITY_OVERRIDES.get() : List.of(), "priorityOverrides");
        var hosts = assignments(loaded ? UnifiedConfig.ORE_HOSTS.get() : List.of(), "oreHosts");
        boolean replaceOres = worldgen || loaded && UnifiedConfig.REPLACE_ORE_BLOCKS.get();
        var tags = registry.listTags().sorted(Comparator.comparing(tag -> tag.key().location().toString())).toList();
        var oreItems = new java.util.HashSet<Item>();
        for (var tag : tags) {
            if (isOreTag(tag.key().location().toString())) tag.forEach(holder -> oreItems.add(holder.value()));
        }

        var targets = new LinkedHashMap<Item, Item>();
        var conflicts = new java.util.HashSet<Item>();
        var priority = Comparator.<Item>comparingInt(item -> {
            int index = priorities.indexOf(BuiltInRegistries.ITEM.getKey(item).getNamespace());
            return index < 0 ? priorities.size() : index;
        }).thenComparing(RuleEngine::id);
        for (var tag : tags) {
            String tagId = tag.key().location().toString();
            if (worldgen && !tagId.startsWith("c:ores/")) continue;
            if (selectors.stream().noneMatch(pattern -> pattern.matcher(tagId).matches())) continue;
            if (ignoredTags.contains(tagId)) {
                if (debug) LOGGER.info("Skipping {} because the tag is excluded", tagId);
                continue;
            }
            var families = new TreeMap<String, List<Item>>();
            for (var holder : tag) {
                Item item = holder.value();
                String itemId = id(item);
                if (item == Items.AIR || ignoredItems.contains(itemId) || (!replaceOres && oreItems.contains(item))) {
                    if (debug) LOGGER.info("Skipping {} in {} because the item is excluded", itemId, tagId);
                    continue;
                }
                String host = oreItems.contains(item) ? oreHost(itemId, tagId, hosts.get(itemId)) : "material";
                if (host == null) {
                    if (debug) LOGGER.info("Skipping {} in {} because its ore host is unknown", itemId, tagId);
                    continue;
                }
                families.computeIfAbsent(host, ignored -> new ArrayList<>()).add(item);
            }
            for (var family : families.entrySet()) {
                var members = family.getValue();
                if (members.size() < 2) {
                    if (debug) LOGGER.info("Skipping {} ({}) because it has fewer than two candidates", tagId, family.getKey());
                    continue;
                }
                String override = overrides.get(tagId);
                var candidates = override == null ? members : members.stream()
                    .filter(item -> override.contains(":") ? id(item).equals(override)
                        : BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(override)).toList();
                if (candidates.size() == 0 || (override == null && members.stream()
                    .map(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace()).distinct().count() != members.size())
                    || (override != null && candidates.size() != 1)) {
                    if (debug) LOGGER.info("Skipping {} ({}) because the target is missing or ambiguous: {}",
                        tagId, family.getKey(), members.stream().map(RuleEngine::id).toList());
                    continue;
                }
                Item target = candidates.stream().min(priority).orElseThrow();
                if (debug) LOGGER.info("Selected {} for {} ({}) by {} from {}", id(target), tagId, family.getKey(),
                    override == null ? "mod priority and item ID" : "priorityOverrides",
                    members.stream().map(RuleEngine::id).sorted().toList());
                for (Item member : members) {
                    Item existing = targets.putIfAbsent(member, target);
                    if (existing != null && existing != target) conflicts.add(member);
                }
            }
        }
        var proposed = Map.copyOf(targets);
        targets.entrySet().removeIf(entry -> {
            Item source = entry.getKey();
            Item target = entry.getValue();
            boolean conflict = conflicts.contains(source) || conflicts.contains(target)
                || proposed.getOrDefault(target, target) != target;
            if (debug && conflict) LOGGER.info("Skipping {} -> {} because matching tags disagree", id(source), id(target));
            return conflict || source == target;
        });
        return Map.copyOf(targets);
    }

    private static boolean isOreTag(String id) {
        return id.equals("c:ores") || id.startsWith("c:ores/");
    }

    static String oreHost(String id, String tag, String configured) {
        String path = id.substring(id.indexOf(':') + 1);
        var grades = GRADES.stream().filter(grade -> containsToken(path, grade)).toList();
        String grade = "/" + String.join("+", grades);
        if (configured != null && HOST_NAME.matcher(configured).matches()) return configured + grade;
        for (String host : HOSTS) {
            if (containsToken(path, host)) return (host.equals("end_stone") ? "end" : host) + grade;
        }
        if (tag.startsWith("c:ores/")) {
            String material = tag.substring("c:ores/".length());
            if (path.equals(material + "_ore") || path.equals("ore_" + material)) return "stone" + grade;
        }
        return null;
    }

    private static boolean containsToken(String path, String token) {
        return ("_" + path + "_").contains("_" + token + "_");
    }

    private static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    static Pattern glob(String match) {
        var regex = new StringBuilder();
        for (String part : match.split("\\*", -1)) {
            if (!regex.isEmpty()) regex.append(".*");
            regex.append(Pattern.quote(part));
        }
        return Pattern.compile(regex.toString());
    }

    static Map<String, String> assignments(List<? extends String> entries, String field) {
        var result = new HashMap<String, String>();
        for (String entry : entries) {
            String[] parts = entry.split("=", 2);
            if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
                LOGGER.warn("Ignoring malformed {} entry {}", field, entry);
                continue;
            }
            result.put(parts[0].strip(), parts[1].strip());
        }
        return result;
    }
}
