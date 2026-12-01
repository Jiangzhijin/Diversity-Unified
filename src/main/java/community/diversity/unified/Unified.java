package community.diversity.unified;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@Mod(Unified.ID)
@EventBusSubscriber(modid = Unified.ID)
public final class Unified {
    public static final String ID = "diversity_unified";
    private static final List<String> PREFERRED = List.of("minecraft", "mekanism", "energizedpower", "tinkers2", "occultism");
    private static final java.util.Set<String> FORMS = java.util.Set.of(
        "raw_materials", "ingots", "nuggets", "dusts", "gems", "ores", "storage_blocks");
    private static volatile Map<Item, Item> targets = Map.of();

    @SubscribeEvent
    public static void refresh(TagsUpdatedEvent event) {
        var registry = event.getRegistries().lookupOrThrow(Registries.ITEM);
        var groups = new HashMap<Item, Item>();
        registry.listTags().sorted(Comparator.comparing(set -> set.key().location().toString())).forEach(set -> {
            var tag = set.key().location();
            var path = tag.getPath().split("/", 2);
            if (!tag.getNamespace().equals("c") || path.length != 2 || !FORMS.contains(path[0])) return;
            var families = set.stream().map(Holder::value).collect(java.util.stream.Collectors.groupingBy(item ->
                path[0].equals("ores") ? oreHost(BuiltInRegistries.ITEM.getKey(item).getPath()) : ""));
            for (var members : families.values()) {
                if (members.size() < 2) continue;
                if (members.stream().map(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace())
                    .distinct().count() != members.size()) continue;
                members.sort(Comparator.comparingInt(Unified::priority)
                    .thenComparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
                var target = members.getFirst();
                members.forEach(item -> groups.putIfAbsent(item, target));
            }
        });
        targets = Map.copyOf(groups);
    }

    private static String oreHost(String id) {
        String quality = "";
        for (String marker : List.of("poor", "dense", "rich", "small", "large")) {
            if (id.matches(".*(?:^|_)" + marker + "(?:_|$).*")) {
                quality = "/" + marker;
                break;
            }
        }
        if (id.contains("deepslate")) return "deepslate" + quality;
        if (id.contains("nether")) return "nether" + quality;
        if (id.contains("blackstone")) return "blackstone" + quality;
        if (id.contains("end_stone") || id.contains("end_ore")) return "end" + quality;
        if (id.matches("(?i).*(granite|diorite|andesite|tuff|slate|sand|basalt).*")) return id;
        return "stone" + quality;
    }

    private static int priority(Item item) {
        int index = PREFERRED.indexOf(BuiltInRegistries.ITEM.getKey(item).getNamespace());
        return index < 0 ? PREFERRED.size() : index;
    }

    public static Item canonical(Item item) {
        return targets.getOrDefault(item, item);
    }

    public static ItemStack normalize(ItemStack stack) {
        if (stack.isEmpty() || !stack.getComponentsPatch().isEmpty()) return stack;
        Item item = canonical(stack.getItem());
        if (item == stack.getItem() || stack.getCount() > item.getDefaultMaxStackSize()) return stack;
        return new ItemStack(item, stack.getCount());
    }

    @SubscribeEvent
    public static void mining(BlockDropsEvent event) {
        for (var drop : event.getDrops()) {
            var normalized = normalize(drop.getItem());
            if (normalized != drop.getItem()) drop.setItem(normalized);
        }
    }

    @SubscribeEvent
    public static void pickup(ItemEntityPickupEvent.Pre event) {
        if (event.getPlayer().level().isClientSide()) return;
        var entity = event.getItemEntity();
        var normalized = normalize(entity.getItem());
        if (entity.getItem() != normalized) entity.setItem(normalized);
    }

    @SubscribeEvent
    public static void consolidate(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        var inventory = player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            var old = inventory.getItem(slot);
            var canonical = normalize(old);
            if (old == canonical) continue;
            for (int otherSlot = 0; otherSlot < 36 && !canonical.isEmpty(); otherSlot++) {
                if (otherSlot == slot) continue;
                var other = inventory.getItem(otherSlot);
                if (other.isEmpty() || !ItemStack.isSameItemSameComponents(canonical, other)) continue;
                int transfer = Math.min(canonical.getCount(), other.getMaxStackSize() - other.getCount());
                if (transfer <= 0) continue;
                other.grow(transfer);
                canonical.shrink(transfer);
            }
            inventory.setItem(slot, canonical.isEmpty() ? ItemStack.EMPTY : canonical);
        }
    }
}
