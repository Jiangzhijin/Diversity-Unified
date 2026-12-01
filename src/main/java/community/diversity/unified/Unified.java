package community.diversity.unified;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import com.mojang.logging.LogUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@Mod(Unified.ID)
@EventBusSubscriber(modid = Unified.ID)
public final class Unified {
    public static final String ID = "diversity_unified";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<String> FORMS = Set.of(
        "raw_materials", "ingots", "nuggets", "dusts", "gems", "ores", "storage_blocks", "plates", "gears");
    private static final Pattern ORE_QUALITY = Pattern.compile("(?:^|_)(poor|dense|rich|small|large)(?:_|$)");
    private static final Pattern OTHER_ORE_HOST = Pattern.compile("granite|diorite|andesite|tuff|slate|sand|basalt");
    private static volatile Map<Item, Item> targets = Map.of();
    private static volatile boolean serverRulesActive;

    public Unified(ModContainer container) {
        container.registerConfig(ModConfig.Type.SYNCED, UnifiedConfig.SPEC, "diversity-unified-server.toml");
    }

    @SubscribeEvent
    public static void refresh(TagsUpdatedEvent event) {
        if (!event.shouldUpdateStaticData()) return;
        if (event instanceof TagsUpdatedEvent.ServerDataLoad && !serverRulesActive) return;
        refreshRules(event.getRegistries());
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        var server = event.getServer();
        serverRulesActive = true;
        // The initial recipe displays are built before NeoForge loads the world's synced config.
        refreshRules(server.registryAccess());
        server.getRecipeManager().finalizeRecipeLoading(server.getWorldData().enabledFeatures());
    }

    private static void refreshRules(RegistryAccess registries) {
        var registry = registries.lookupOrThrow(Registries.ITEM);
        boolean loaded = UnifiedConfig.SPEC.isLoaded();
        var priorities = loaded ? UnifiedConfig.MOD_PRIORITIES.get() : UnifiedConfig.DEFAULT_PRIORITIES;
        var ignoredItems = loaded ? Set.copyOf(UnifiedConfig.IGNORED_ITEMS.get()) : Set.<String>of();
        var ignoredTags = loaded ? Set.copyOf(UnifiedConfig.IGNORED_TAGS.get()) : Set.<String>of();
        boolean replaceOreBlocks = loaded && UnifiedConfig.REPLACE_ORE_BLOCKS.get();
        var oreItems = new java.util.HashSet<Item>();
        if (!replaceOreBlocks) {
            registry.listTags().filter(set -> {
                var id = set.key().location();
                return id.getNamespace().equals("c") && (id.getPath().equals("ores") || id.getPath().startsWith("ores/"));
            }).forEach(set -> set.forEach(holder -> oreItems.add(holder.value())));
        }
        var groups = new HashMap<Item, Item>();
        registry.listTags().sorted(Comparator.comparing(set -> set.key().location().toString())).forEach(set -> {
            var tag = set.key().location();
            var path = tag.getPath().split("/", 2);
            if (ignoredTags.contains(tag.toString()) || !tag.getNamespace().equals("c") || path.length != 2 || !FORMS.contains(path[0])) return;
            var families = set.stream().map(Holder::value)
                .filter(item -> item != Items.AIR && !oreItems.contains(item)
                    && !ignoredItems.contains(BuiltInRegistries.ITEM.getKey(item).toString()))
                .collect(java.util.stream.Collectors.groupingBy(item ->
                path[0].equals("ores") ? oreHost(BuiltInRegistries.ITEM.getKey(item).getPath()) : ""));
            for (var members : families.values()) {
                if (members.size() < 2) continue;
                if (members.stream().map(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace())
                    .distinct().count() != members.size()) continue;
                members.sort(Comparator.<Item>comparingInt(item -> priority(item, priorities))
                    .thenComparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
                var target = members.getFirst();
                members.forEach(item -> groups.putIfAbsent(item, target));
            }
        });
        // Skip mappings whose target belongs to a different canonical group.
        var resolved = Map.copyOf(groups);
        groups.entrySet().removeIf(entry ->
            resolved.getOrDefault(entry.getValue(), entry.getValue()) != entry.getValue());
        targets = Map.copyOf(groups);
        if (loaded && UnifiedConfig.DEBUG_LOG.get()) {
            groups.entrySet().stream().filter(entry -> entry.getKey() != entry.getValue())
                .sorted(Comparator.comparing(entry -> BuiltInRegistries.ITEM.getKey(entry.getKey()).toString()))
                .forEach(entry -> LOGGER.info("Unified {} -> {}", BuiltInRegistries.ITEM.getKey(entry.getKey()),
                    BuiltInRegistries.ITEM.getKey(entry.getValue())));
        }
    }

    private static String oreHost(String id) {
        var matcher = ORE_QUALITY.matcher(id);
        String quality = matcher.find() ? "/" + matcher.group(1) : "";
        if (id.contains("deepslate")) return "deepslate" + quality;
        if (id.contains("nether")) return "nether" + quality;
        if (id.contains("blackstone")) return "blackstone" + quality;
        if (id.contains("end_stone") || id.contains("end_ore")) return "end" + quality;
        if (OTHER_ORE_HOST.matcher(id).find()) return id;
        return "stone" + quality;
    }

    private static int priority(Item item, List<? extends String> priorities) {
        int index = priorities.indexOf(BuiltInRegistries.ITEM.getKey(item).getNamespace());
        return index < 0 ? priorities.size() : index;
    }

    public static Item canonical(Item item) {
        return targets.getOrDefault(item, item);
    }

    private static Item replacement(Item source, int count) {
        Item target = canonical(source);
        if (target == source || count > target.getDefaultMaxStackSize()) return source;
        var sourceComponents = source.components();
        var targetComponents = target.components();
        for (var type : sourceComponents.keySet()) {
            if (type == DataComponents.ITEM_NAME || type == DataComponents.ITEM_MODEL
                || type == DataComponents.MAX_STACK_SIZE) continue;
            if (!java.util.Objects.equals(sourceComponents.get(type), targetComponents.get(type))) return source;
        }
        for (var type : targetComponents.keySet()) {
            if (type != DataComponents.ITEM_NAME && type != DataComponents.ITEM_MODEL
                && type != DataComponents.MAX_STACK_SIZE && !sourceComponents.has(type)) return source;
        }
        return target;
    }

    public static ItemStack normalize(ItemStack stack) {
        if (stack.isEmpty() || !stack.getComponentsPatch().isEmpty()) return stack;
        Item target = replacement(stack.getItem(), stack.getCount());
        return target == stack.getItem() ? stack : new ItemStack(target, stack.getCount());
    }

    public static ItemStackTemplate normalizeTemplate(ItemStackTemplate template) {
        if (template == null || !template.components().isEmpty()) return template;
        Item source = template.typeHolder().value();
        Item target = replacement(source, template.count());
        return target == source ? template
            : new ItemStackTemplate(target.builtInRegistryHolder(), template.count(), template.components());
    }

    @SubscribeEvent
    public static void clearServerTargets(ServerStoppedEvent event) {
        targets = Map.of();
        serverRulesActive = false;
    }

    static void clearClientTargets() {
        if (!serverRulesActive) targets = Map.of();
    }

    @SubscribeEvent
    public static void mining(BlockDropsEvent event) {
        for (var drop : event.getDrops()) {
            var normalized = normalize(drop.getItem());
            if (normalized != drop.getItem()) drop.setItem(normalized);
        }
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
