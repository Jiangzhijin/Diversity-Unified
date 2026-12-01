package community.diversity.unified;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.advancements.triggers.RecipeCraftedTrigger;
import net.minecraft.advancements.triggers.RecipeUnlockedTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;
import org.slf4j.Logger;

public final class RecipeRewriter {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<Class<?>> TYPES = Set.of(ShapedRecipe.class, ShapelessRecipe.class,
        SmeltingRecipe.class, BlastingRecipe.class, SmokingRecipe.class, CampfireCookingRecipe.class,
        StonecutterRecipe.class, SmithingTransformRecipe.class, SmithingTrimRecipe.class);

    private static final Set<String> MEKANISM_ITEM_RECIPES = Set.of(
        "mekanism:combining", "mekanism:enriching", "mekanism:crushing", "mekanism:smelting");

    private static final Set<String> CREATE_PROCESSING_RECIPES = Set.of(
        "create:crushing", "create:milling", "create:cutting", "create:pressing",
        "create:splashing", "create:haunting");

    private RecipeRewriter() {}

    public static List<RecipeHolder<?>> rewrite(Collection<RecipeHolder<?>> originals,
        HolderLookup.Provider registries, FeatureFlagSet enabledFeatures) {
        var ops = RegistryOps.create(JsonOps.INSTANCE, registries);
        var targets = Unified.targets();
        if (targets.isEmpty()) return List.copyOf(originals);
        var families = new HashMap<Item, List<Item>>();
        targets.forEach((source, target) -> {
            if (source.isEnabled(enabledFeatures) && target.isEnabled(enabledFeatures)) {
                var members = families.computeIfAbsent(target, key -> new ArrayList<>(List.of(key)));
                members.add(source);
            }
        });
        var ignored = UnifiedConfig.SPEC.isLoaded()
            ? UnifiedConfig.IGNORED_RECIPES.get().stream().map(RuleEngine::glob).toList()
            : List.<java.util.regex.Pattern>of();
        var additionalMachines = UnifiedConfig.SPEC.isLoaded()
            ? Set.copyOf(UnifiedConfig.MACHINE_SERIALIZERS.get()) : Set.<String>of();
        boolean debug = UnifiedConfig.enabled(UnifiedConfig.DEBUG_LOG);
        boolean deduplicate = UnifiedConfig.enabled(UnifiedConfig.DEDUPLICATE_RECIPES);
        var protectedIds = deduplicate ? protectedRecipes(registries) : Set.<ResourceKey<Recipe<?>>>of();
        var seen = new HashMap<JsonElement, ResourceKey<Recipe<?>>>();
        var rewritten = new ArrayList<RecipeHolder<?>>(originals.size());

        for (var holder : originals) {
            Recipe<?> recipe = holder.value();
            String id = holder.id().identifier().toString();
            var serializerId = net.minecraft.core.registries.BuiltInRegistries.RECIPE_SERIALIZER.getKey(recipe.getSerializer());
            boolean mekanism = serializerId != null && MEKANISM_ITEM_RECIPES.contains(serializerId.toString());
            boolean machine = serializerId != null && (CREATE_PROCESSING_RECIPES.contains(serializerId.toString())
                || additionalMachines.contains(serializerId.toString()));
            if ((!TYPES.contains(recipe.getClass()) && !mekanism && !machine) || ignored.stream().anyMatch(p -> p.matcher(id).matches())) {
                rewritten.add(holder);
                continue;
            }
            try {
                var original = Recipe.DIRECT_CODEC.encodeStart(ops, recipe).result().orElse(null);
                if (!(original instanceof JsonObject data)) {
                    rewritten.add(holder);
                    continue;
                }
                var next = data.deepCopy();
                if (UnifiedConfig.enabled(UnifiedConfig.RECIPE_SUBSTITUTION)) {
                    if (next.get("key") instanceof JsonObject keys) {
                        for (var field : keys.entrySet()) {
                            field.setValue(expand(field.getValue(), ops, targets, families));
                        }
                    }
                    if (next.get("ingredients") instanceof com.google.gson.JsonArray ingredients) {
                        for (int index = 0; index < ingredients.size(); index++) {
                            ingredients.set(index, expand(ingredients.get(index), ops, targets, families));
                        }
                    }
                    for (String field : List.of("ingredient", "template", "base", "addition")) {
                        if (next.has(field)) next.add(field, expand(next.get(field), ops, targets, families));
                    }
                }
                if (mekanism && UnifiedConfig.enabled(UnifiedConfig.RECIPE_SUBSTITUTION)) {
                    for (String field : List.of("input", "main_input", "extra_input")) {
                        if (next.get(field) instanceof JsonObject input && input.has("ingredient")) {
                            input.add("ingredient", expand(input.get("ingredient"), ops, targets, families));
                        }
                    }
                }
                String outputField = mekanism ? "output" : "result";
                if (next.has(outputField)) {
                    next.add(outputField, replaceResult(next.get(outputField), ops, enabledFeatures));
                }
                if (machine) {
                    for (String field : List.of("results", "outputs")) {
                        if (next.get(field) instanceof com.google.gson.JsonArray results) {
                            for (int index = 0; index < results.size(); index++) {
                                JsonElement result = results.get(index);
                                if (result instanceof JsonObject entry && entry.has("stack")) {
                                    entry.add("stack", replaceResult(entry.get("stack"), ops, enabledFeatures));
                                } else {
                                    results.set(index, replaceResult(result, ops, enabledFeatures));
                                }
                            }
                        }
                    }
                }
                if (next.equals(data)) {
                    if (deduplicate && !mekanism && !machine) seen.putIfAbsent(data, holder.id());
                    rewritten.add(holder);
                    continue;
                }
                var replacement = Recipe.DIRECT_CODEC.parse(ops, next).result().orElse(null);
                if (replacement == null) {
                    if (debug) LOGGER.info("Skipped recipe {} because the rewritten recipe failed validation", id);
                    rewritten.add(holder);
                    continue;
                }
                var previous = deduplicate && !mekanism && !machine ? seen.putIfAbsent(next, holder.id()) : null;
                if (previous != null && !protectedIds.contains(holder.id())) {
                    if (debug) LOGGER.info("Removed identical recipe {} in favor of {}", id, previous.identifier());
                    continue;
                }
                if (debug) LOGGER.info("Rewrote recipe {}", id);
                rewritten.add(new RecipeHolder<>(holder.id(), replacement));
            } catch (RuntimeException error) {
                LOGGER.warn("Keeping original recipe {}", id, error);
                rewritten.add(holder);
            }
        }
        return rewritten;
    }

    private static JsonElement replaceResult(JsonElement value, RegistryOps<JsonElement> ops,
        FeatureFlagSet features) {
        var result = ItemStackTemplate.CODEC.parse(ops, value).result().orElse(null);
        var normalized = Unified.normalizeTemplate(result);
        if (normalized == result || !normalized.typeHolder().value().isEnabled(features)) return value;
        var encoded = ItemStackTemplate.CODEC.encodeStart(ops, normalized).result().orElse(null);
        if (value instanceof JsonObject original && encoded instanceof JsonObject stack && stack.has("id")) {
            var copy = original.deepCopy();
            copy.add("id", stack.get("id"));
            return copy;
        }
        return encoded == null ? value : encoded;
    }

    private static JsonElement expand(JsonElement value, RegistryOps<JsonElement> ops,
        Map<Item, Item> targets, Map<Item, List<Item>> families) {
        var ingredient = Ingredient.CODEC.parse(ops, value).result().orElse(null);
        if (ingredient == null || ingredient.isCustom()) return value;
        var items = new java.util.LinkedHashSet<Item>();
        ingredient.items().forEach(holder -> items.add(holder.value()));
        int originalSize = items.size();
        for (Item item : List.copyOf(items)) {
            var family = families.get(targets.getOrDefault(item, item));
            if (family == null) continue;
            // Preserve recipe-specific remainders when adding alternatives.
            for (Item member : family) {
                if (Unified.sameMaterialBehavior(item, member)) items.add(member);
            }
        }
        if (items.size() == originalSize) return value;
        return Ingredient.CODEC.encodeStart(ops, Ingredient.of(items.stream()
            .sorted(java.util.Comparator.comparing(item -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString()))))
            .result().orElse(value);
    }

    private static Set<ResourceKey<Recipe<?>>> protectedRecipes(HolderLookup.Provider registries) {
        var protectedIds = new HashSet<ResourceKey<Recipe<?>>>();
        registries.lookupOrThrow(Registries.ADVANCEMENT).listElements().forEach(holder -> {
            var advancement = holder.value();
            protectedIds.addAll(advancement.rewards().recipes());
            advancement.criteria().values().forEach(criterion -> {
                switch (criterion.triggerInstance()) {
                    case RecipeCraftedTrigger.TriggerInstance recipe ->
                        recipe.recipes().forEach(ref -> ref.unwrapKey().ifPresent(protectedIds::add));
                    case RecipeUnlockedTrigger.TriggerInstance recipe ->
                        recipe.recipes().forEach(ref -> ref.unwrapKey().ifPresent(protectedIds::add));
                    default -> {}
                }
            });
        });
        return protectedIds;
    }
}
