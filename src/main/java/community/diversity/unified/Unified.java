package community.diversity.unified;

import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@Mod(Unified.ID)
@EventBusSubscriber(modid = Unified.ID)
public final class Unified {
    public static final String ID = "diversity_unified";
    private static volatile Map<Item, Item> targets = Map.of();
    private static volatile boolean serverRulesActive;
    private static volatile boolean remoteRulesReceived;

    public static boolean hasServerRules() {
        return serverRulesActive;
    }

    public Unified(ModContainer container) {
        container.registerConfig(ModConfig.Type.SYNCED, UnifiedConfig.SPEC, "diversity-unified-server.toml");
    }

    @SubscribeEvent
    public static void refresh(TagsUpdatedEvent event) {
        if (!event.shouldUpdateStaticData()) return;
        if (event instanceof TagsUpdatedEvent.ServerDataLoad && !serverRulesActive) return;
        if (event instanceof TagsUpdatedEvent.ClientPacketReceived && remoteRulesReceived) return;
        refreshRules(event.getRegistries());
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        var server = event.getServer();
        serverRulesActive = true;
        // The initial recipe displays are built before NeoForge loads the world's synced config.
        refreshRules(server.registryAccess());
        OreGeneration.initialize(server.registryAccess());
        server.getRecipeManager().finalizeRecipeLoading(server.getWorldData().enabledFeatures());
    }

    private static void refreshRules(RegistryAccess registries) {
        targets = RuleEngine.build(registries.lookupOrThrow(Registries.ITEM));
    }

    static Map<Item, Item> targets() {
        return targets;
    }

    public static Item canonical(Item item) {
        return targets.getOrDefault(item, item);
    }

    private static Item replacement(Item source, int count) {
        Item target = canonical(source);
        if (target == source || count > target.getDefaultMaxStackSize()) return source;
        return sameMaterialBehavior(source, target) ? target : source;
    }

    static boolean sameMaterialBehavior(Item source, Item target) {
        var sourceComponents = source.components();
        var targetComponents = target.components();
        for (var type : sourceComponents.keySet()) {
            if (type == DataComponents.ITEM_NAME || type == DataComponents.ITEM_MODEL
                || type == DataComponents.MAX_STACK_SIZE) continue;
            if (!java.util.Objects.equals(sourceComponents.get(type), targetComponents.get(type))) return false;
        }
        for (var type : targetComponents.keySet()) {
            if (type != DataComponents.ITEM_NAME && type != DataComponents.ITEM_MODEL
                && type != DataComponents.MAX_STACK_SIZE && !sourceComponents.has(type)) return false;
        }
        return java.util.Objects.equals(source.getCraftingRemainder(), target.getCraftingRemainder());
    }

    public static ItemStack normalize(ItemStack stack) {
        return UnifiedConfig.enabled(UnifiedConfig.OUTPUT_UNIFICATION) ? normalizeStack(stack) : stack;
    }

    private static ItemStack normalizeStack(ItemStack stack) {
        if (stack.isEmpty() || !stack.getComponentsPatch().isEmpty()) return stack;
        Item target = replacement(stack.getItem(), stack.getCount());
        return target == stack.getItem() ? stack : new ItemStack(target, stack.getCount());
    }

    public static ItemStackTemplate normalizeTemplate(ItemStackTemplate template) {
        if (!UnifiedConfig.enabled(UnifiedConfig.OUTPUT_UNIFICATION) || template == null || !template.components().isEmpty()) return template;
        Item source = template.typeHolder().value();
        Item target = replacement(source, template.count());
        return target == source ? template
            : new ItemStackTemplate(target.builtInRegistryHolder(), template.count(), template.components());
    }

    @SubscribeEvent
    public static void clearServerTargets(ServerStoppedEvent event) {
        targets = Map.of();
        serverRulesActive = false;
        OreGeneration.clear();
    }

    static void acceptRemoteTargets(Map<Item, Item> remoteTargets) {
        if (serverRulesActive) return;
        remoteRulesReceived = true;
        targets = remoteTargets;
    }

    static void clearClientTargets() {
        remoteRulesReceived = false;
        if (!serverRulesActive) targets = Map.of();
    }

    public static void normalizeLoot(java.util.List<ItemStack> loot,
        net.minecraft.world.level.storage.loot.LootContext context) {
        if (!hasServerRules()) return;
        var table = context.getQueriedLootTableId();
        if (UnifiedConfig.SPEC.isLoaded() && table != null
            && UnifiedConfig.IGNORED_LOOT_TABLES.get().contains(table.toString())) return;
        for (int slot = 0; slot < loot.size(); slot++) {
            ItemStack stack = loot.get(slot);
            ItemStack normalized = normalize(stack);
            if (normalized.getItem().isEnabled(context.getLevel().enabledFeatures())) loot.set(slot, normalized);
        }
    }

    @SubscribeEvent
    public static void consolidate(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        if (!UnifiedConfig.enabled(UnifiedConfig.INVENTORY_UNIFICATION)) return;
        var inventory = player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            var old = inventory.getItem(slot);
            var canonical = normalizeStack(old);
            if (old == canonical || !canonical.getItem().isEnabled(player.level().enabledFeatures())) continue;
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
