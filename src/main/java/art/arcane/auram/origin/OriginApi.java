package art.arcane.auram.origin;

import art.arcane.auram.Auram;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.Consumer;

public final class OriginApi {
    private static final String TRAVEL_UNLOCKED = "TravelUnlocked";
    public static final ResourceLocation KITCHEN_SINK = new ResourceLocation(Auram.MODID, "kitchen_sink");
    public static final ResourceLocation DUNE = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "dune");
    public static final ResourceLocation HELL = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "hell");
    public static final ResourceLocation ARCANE = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "arcane");
    public static final ResourceLocation UMBRAL = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "umbral");
    public static final ResourceLocation CLOUD = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "cloud");
    public static final ResourceLocation ARISTOCRAT = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "aristocrat");
    public static final ResourceLocation RANDOM = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "random");
    private static final Map<ResourceLocation, Integer> BUILTIN_ORDER = Map.of(KITCHEN_SINK, 0, DUNE, 1, HELL, 2,
            ARCANE, 3, UMBRAL, 4, CLOUD, 5, ARISTOCRAT, 6);
    private static final String PROFILE = "auram:origin";
    private static final String ID = "Id";
    private static final String DATA = "Data";
    private static final Map<ResourceLocation, OriginDefinition> DEFINITIONS = new ConcurrentSkipListMap<>();
    private static volatile List<ItemStack> globalStarterItems = List.of(new ItemStack(Items.BREAD, 16));

    static {
        define(new OriginDefinition(KITCHEN_SINK, "gui.auram.origin.kitchen_sink",
                new ResourceLocation(Auram.MODID, "textures/gui/origins/kitchen_sink.png"), 0x87cdc7,
                List.of(new ItemStack(Items.STONE_AXE)), Map.of(), List.of(), 20, new CompoundTag()));
        define(new OriginDefinition(DUNE, "gui.auram.origin.dune",
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/item/spyglass.png"), 0xdca76b,
                List.of(), Map.of(), List.of(), 20, new CompoundTag()));
        define(new OriginDefinition(HELL, "gui.auram.origin.hell",
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/item/blaze_powder.png"), 0xf06a38,
                List.of(new ItemStack(Items.COOKED_PORKCHOP, 24), new ItemStack(Items.SAND, 32),
                        new ItemStack(Items.BLACKSTONE, 24)), Map.of(), List.of(), 20, new CompoundTag()));
        define(new OriginDefinition(ARCANE, "gui.auram.origin.arcane",
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/item/amethyst_shard.png"), 0xa58bdf,
                List.of(), Map.of(), List.of(), 20, new CompoundTag()));
        define(new OriginDefinition(UMBRAL, "gui.auram.origin.umbral",
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/crying_obsidian.png"), 0x9368d4,
                List.of(new ItemStack(Items.GLOWSTONE_DUST, 36)), Map.of(), List.of(), 20, new CompoundTag()));
        define(new OriginDefinition(CLOUD, "gui.auram.origin.cloud",
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/item/feather.png"), 0xe1bc68,
                List.of(new ItemStack(Items.STONE_AXE)), Map.of(), List.of(), 20, new CompoundTag()));
        define(new OriginDefinition(ARISTOCRAT, "gui.auram.origin.aristocrat",
                ResourceLocation.fromNamespaceAndPath("minecraft", "textures/item/golden_helmet.png"), 0xc9905c,
                List.of(new ItemStack(Items.DARK_OAK_PLANKS, 8)), Map.of(), List.of(), 20, new CompoundTag()));
    }

    private OriginApi() {}

    /** Publishes the current configuration for an origin ID. Existing selections keep the same ID. */
    public static void define(OriginDefinition definition) {
        if (RANDOM.equals(definition.id())) throw new IllegalArgumentException("The Random origin ID is reserved");
        DEFINITIONS.put(definition.id(), definition);
    }

    public static Collection<OriginDefinition> definitions() {
        return DEFINITIONS.values().stream()
                .sorted(Comparator.comparingInt(origin -> BUILTIN_ORDER.getOrDefault(origin.id(), BUILTIN_ORDER.size())))
                .toList();
    }

    public static Optional<OriginDefinition> definition(ResourceLocation id) {
        return id == null ? Optional.empty() : Optional.ofNullable(DEFINITIONS.get(id));
    }

    /** Replaces the inventory items shared by origins for future selections. */
    public static void setGlobalStarterItems(List<ItemStack> items) {
        globalStarterItems = OriginDefinition.copyStacks(items);
    }

    /** Returns fresh stacks in grant order, with shared items first when the origin inherits them. */
    public static List<ItemStack> starterItems(OriginDefinition origin) {
        List<ItemStack> additions = origin.items();
        if (!origin.inheritsGlobalStarterItems()) return additions;
        var items = new ArrayList<>(OriginDefinition.copyStacks(globalStarterItems));
        items.addAll(additions);
        return List.copyOf(items);
    }

    public static Optional<ResourceLocation> currentOrigin(Player player) {
        String id = profile(player).getString(ID);
        return id.isEmpty() ? Optional.empty() : Optional.ofNullable(ResourceLocation.tryParse(id));
    }

    public static Optional<OriginDefinition> currentDefinition(Player player) {
        return currentOrigin(player).flatMap(OriginApi::definition);
    }

    public static boolean isOriginTravelUnlocked(ServerPlayer player) {
        var profile = profile(player);
        return profile.getBoolean(TRAVEL_UNLOCKED) || KITCHEN_SINK.toString().equals(profile.getString(ID));
    }

    public static void setOriginTravelUnlocked(ServerPlayer player, boolean unlocked) {
        CompoundTag profile = profile(player);
        profile.putBoolean(TRAVEL_UNLOCKED, unlocked);
        save(player, profile);
    }

    public static CompoundTag playerData(ServerPlayer player) {
        return profile(player).getCompound(DATA).copy();
    }

    /** Applies an update on the server thread. The editor receives an isolated copy. */
    public static void updatePlayerData(ServerPlayer player, Consumer<CompoundTag> edit) {
        CompoundTag data = playerData(player);
        edit.accept(data);
        CompoundTag profile = profile(player);
        profile.put(DATA, data.copy());
        save(player, profile);
    }

    static CompoundTag profile(Player player) {
        return profileFromForgeData(player.getPersistentData());
    }

    static CompoundTag profileFromForgeData(CompoundTag forgeData) {
        return forgeData.getCompound(Player.PERSISTED_NBT_TAG).getCompound(PROFILE);
    }

    static void save(Player player, CompoundTag profile) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(PROFILE, profile);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    static void select(ServerPlayer player, ResourceLocation id) {
        syncSelection(player, id);
    }

    static void syncSelection(Player player, ResourceLocation id) {
        CompoundTag profile = profile(player);
        if (id == null) profile.remove(ID);
        else profile.putString(ID, id.toString());
        save(player, profile);
    }
}
