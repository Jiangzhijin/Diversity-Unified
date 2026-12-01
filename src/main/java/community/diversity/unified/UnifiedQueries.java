package community.diversity.unified;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.Identifier;

/** Read-only queries for Java callers and scripting environments that expose Java classes. */
public final class UnifiedQueries {
    private UnifiedQueries() {}

    public static String target(String itemId) {
        var id = Identifier.tryParse(itemId);
        if (id == null) return itemId;
        return BuiltInRegistries.ITEM.getOptional(id)
            .map(Unified::canonical)
            .map(item -> BuiltInRegistries.ITEM.getKey(item).toString())
            .orElse(itemId);
    }
    public static List<String> tagTargets(String tagId) {
        var id = Identifier.tryParse(tagId);
        if (id == null) return List.of();
        return BuiltInRegistries.ITEM.get(TagKey.create(Registries.ITEM, id))
            .stream().flatMap(set -> set.stream()).map(Holder::value)
            .map(Unified::canonical).map(item -> BuiltInRegistries.ITEM.getKey(item).toString())
            .distinct().sorted().toList();
    }
}
