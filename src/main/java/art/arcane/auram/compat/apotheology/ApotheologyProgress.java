package art.arcane.auram.compat.apotheology;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.TradeWithVillagerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Map;
import java.util.Set;

public final class ApotheologyProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "apotheology");
    public static final ResourceLocation ICON = nativeId("sigil_of_rebirth");
    private static final String MOD = "apotheosis";
    private static final String DATA = "auram.apotheology";
    private static final Set<String> STARTERS = Set.of("hellshelf", "seashelf", "salvaging_table",
            "gem_cutting_table", "simple_reforging_table", "ender_lead", "potion_charm");
    private static final Set<String> HARDWARE = Set.of(
            "hellshelf", "seashelf", "infused_hellshelf", "infused_seashelf", "blazing_hellshelf", "glowing_hellshelf",
            "crystal_seashelf", "heart_seashelf", "dormant_deepshelf", "deepshelf", "echoing_deepshelf", "soul_touched_deepshelf",
            "echoing_sculkshelf", "soul_touched_sculkshelf", "endshelf", "pearl_endshelf", "draconic_endshelf",
            "filtering_shelf", "treasure_shelf", "rectifier", "rectifier_t2", "rectifier_t3", "sightshelf", "sightshelf_t2",
            "beeshelf", "melonshelf", "stoneshelf", "library", "ender_library", "warden_tendril", "infused_breath",
            "weapon_tome", "pickaxe_tome", "bow_tome", "helmet_tome", "scrap_tome", "improved_scrap_tome", "extraction_tome",
            "prismatic_web", "inert_trident", "salvaging_table", "gem_cutting_table", "simple_reforging_table", "reforging_table",
            "augmenting_table", "gem_fused_slate", "gem_dust", "sigil_of_rebirth", "sigil_of_enhancement",
            "sigil_of_socketing", "sigil_of_withdrawal", "sigil_of_unnaming", "common_material", "uncommon_material",
            "rare_material", "epic_material", "mythic_material", "ender_lead", "potion_charm", "obsidian_arrow",
            "broadhead_arrow", "explosive_arrow", "iron_mining_arrow", "diamond_mining_arrow");
    private static final Map<String, String> NATIVE_PROOFS = Map.ofEntries(
            Map.entry("affix/root", "field/affix"), Map.entry("affix/gem", "field/gem"), Map.entry("affix/boss", "field/trophy"),
            Map.entry("affix/chests", "field/cache"), Map.entry("affix/random", "field/random"), Map.entry("affix/merchant", "field/merchant"),
            Map.entry("affix/rare", "field/rare"), Map.entry("affix/epic", "field/epic"), Map.entry("affix/mythic", "field/mythic"),
            Map.entry("affix/rare_gem", "field/rare_gem"), Map.entry("affix/mythic_gem", "field/mythic_gem"),
            Map.entry("affix/socket", "acquire/socketed"), Map.entry("affix/gem_cut", "work/cut"),
            Map.entry("enchanting/30ench", "table/30"), Map.entry("enchanting/60ench", "table/60"),
            Map.entry("enchanting/80ench", "table/80"), Map.entry("enchanting/100ench", "table/100"),
            Map.entry("enchanting/enchanting_stats", "table/stats"), Map.entry("enchanting/max_rectified", "table/rectified"),
            Map.entry("enchanting/max_stable", "table/stable"),
            Map.entry("spawner/root", "spawner/acquired"), Map.entry("spawner/modifier", "spawner/modify"),
            Map.entry("spawner/redstone", "spawner/redstone"), Map.entry("spawner/noai", "spawner/noai"),
            Map.entry("spawner/light", "spawner/light"), Map.entry("spawner/players", "spawner/remote"),
            Map.entry("spawner/conditions", "spawner/conditions"), Map.entry("spawner/ultimate_spawner", "spawner/ultimate"));
    private static PlayerSection<Enrollment> enrollment;

    private ApotheologyProgress() {}

    private static ResourceLocation nativeId(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD, path);
    }

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Apotheology", "Read the Chronicle of Shadows and put its six arts to work.",
                ICON, 0x9D7ADF);
        CarriedGuideOpened.listen(ApotheologyProgress::chronicle, ApotheologyProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(ApotheologyProgress::login);
        bus.addListener(ApotheologyProgress::tick);
        bus.addListener(ApotheologyProgress::heldGuide);
        bus.addListener(ApotheologyProgress::crafted);
        bus.addListener(EventPriority.LOWEST, ApotheologyProgress::placed);
        bus.addListener(ApotheologyProgress::nativeAdvance);
        bus.addListener(EventPriority.LOWEST, ApotheologyProgress::killed);
        bus.addListener(ApotheologyProgress::traded);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("apotheology_enrollment", Enrollment.class, Enrollment::new);
        ApotheologyAdaptations.register(registrar);
    }

    private static String nativeItem(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return MOD.equals(id.getNamespace()) ? id.getPath() : "";
    }

    public static boolean chronicle(ItemStack stack) {
        ResourceLocation book = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "patchouli".equals(book.getNamespace()) && "guide_book".equals(book.getPath()) && stack.hasTag()
                && "apotheosis:apoth_chronicle".equals(stack.getTag().getString("patchouli:book"));
    }

    private static void heldGuide(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot().getType() == EquipmentSlot.Type.HAND
                && chronicle(event.getTo())) discover(player);
    }

    private static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) reconcile(player);
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player
                && player.tickCount % 40 == 0) reconcile(player);
    }

    private static void reconcile(ServerPlayer player) {
        if (!GameplaySkillXp.eligible(player) || enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (!state.checkedNative) {
            state.checkedNative = true;
            for (var entry : NATIVE_PROOFS.entrySet()) {
                var advancement = player.server.getAdvancements().getAdvancement(nativeId(entry.getKey()));
                if (advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone()) {
                    nativeProof(player, entry.getValue());
                }
            }
        }
        if (state.enrolled) return;
        if (has(player, "discovery") || chronicle(player.getMainHandItem()) || chronicle(player.getOffhandItem())) {
            discover(player);
            return;
        }
        for (String starter : STARTERS) {
            Item item = BuiltInRegistries.ITEM.get(nativeId(starter));
            if (item != Items.AIR && qualifiesForItem(player, starter, item)) {
                discover(player);
                return;
            }
        }
        for (ItemStack stack : player.getInventory().items) {
            if (AffixHelper.hasAffixes(stack)) nativeProof(player, "field/affix");
            else if ("gem".equals(nativeItem(stack)) && GemInstance.unsocketed(stack).isValidUnsocketed()) {
                nativeProof(player, "field/gem");
            }
        }
    }

    private static void nativeAdvance(AdvancementEvent.AdvancementEarnEvent event) {
        ResourceLocation id = event.getAdvancement().getId();
        if (!MOD.equals(id.getNamespace()) || !(event.getEntity() instanceof ServerPlayer player)) return;
        String key = NATIVE_PROOFS.get(id.getPath());
        if (key != null) nativeProof(player, key);
    }

    private static void nativeProof(ServerPlayer player, String key) {
        record(player, key, key.equals("table/100") || key.equals("spawner/ultimate") ? 28 : 12);
        if (key.startsWith("table/") && !key.equals("table/stats")) record(player, "work/enchant", 14);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        String part = nativeItem(event.getCrafting());
        if (STARTERS.contains(part)) discover(player);
        if (HARDWARE.contains(part) && has(player, "discovery")) {
            record(player, "made/" + part, 8);
            repeat(player, "equipment", 1, 30);
        }
    }

    private static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(event.getPlacedBlock().getBlock().asItem());
        if (MOD.equals(id.getNamespace()) && STARTERS.contains(id.getPath())) discover(player);
        if (MOD.equals(id.getNamespace()) && HARDWARE.contains(id.getPath()) && has(player, "discovery")) {
            remember(player, "installed/" + id.getPath());
        }
    }

    private static void killed(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        if (event.getEntity().getPersistentData().getBoolean("apoth.boss")) {
            record(player, "field/boss", 26);
            repeat(player, "bosses", 5, 45);
        } else if (event.getEntity().getType() == EntityType.WARDEN && has(player, "discovery")) {
            record(player, "field/warden", 22);
        }
    }

    private static void traded(TradeWithVillagerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getAbstractVillager() instanceof WanderingTrader
                && AffixHelper.hasAffixes(event.getMerchantOffer().getResult())) {
            record(player, "field/trade", 18);
            repeat(player, "trades", 3, 18);
        }
    }

    public static void enchanted(Player user, ItemStack output, boolean infusion) {
        if (!(user instanceof ServerPlayer player) || output.isEmpty()) return;
        record(player, "work/enchant", 14);
        repeat(player, "enchanting", 3, 48);
        if (infusion && GameplaySkillXp.eligible(player)) {
            record(player, "work/infusion", 18);
            String path = nativeItem(output);
            if (HARDWARE.contains(path)) record(player, "infusion/" + path, 13);
            if ("potion_charm".equals(path) && output.getTag() != null && output.getTag().getBoolean("Unbreakable")) {
                record(player, "charm/unbreakable", 27);
            }
        }
    }

    public static void reclaimed(Player user, boolean material) {
        if (!(user instanceof ServerPlayer player)) return;
        record(player, "work/salvage", 12);
        if (material) record(player, "work/reclaim", 15);
        repeat(player, "salvage", 2, 38);
    }

    public static void cut(Player user, ItemStack output) {
        if (!(user instanceof ServerPlayer player)) return;
        record(player, "work/cut", 18);
        var rarity = AffixHelper.getRarity(output);
        if (rarity.isBound() && "ancient".equals(rarity.getId().getPath())) {
            record(player, "cut/ancient", 26);
        }
        repeat(player, "cutting", 3, 38);
    }

    public static void reforged(Player user, LootRarity rarity) {
        if (!(user instanceof ServerPlayer player)) return;
        record(player, "work/reforge", 19);
        ResourceLocation id = RarityRegistry.INSTANCE.getKey(rarity);
        if (nativeId("mythic").equals(id)) record(player, "reforge/mythic", 27);
        if (nativeId("rare").equals(id)) record(player, "reforge/rare", 19);
        repeat(player, "reforging", 4, 42);
    }

    public static void smithing(Player user, String operation) {
        if (!(user instanceof ServerPlayer player)) return;
        record(player, "work/" + operation, 16);
        repeat(player, "socketing", 2, 28);
    }

    public static void augmented(Player user) {
        if (!(user instanceof ServerPlayer player)) return;
        record(player, "work/augment", 24);
        repeat(player, "augmenting", 4, 32);
    }

    public static void spawnerHarvest(Player user) {
        if (!(user instanceof ServerPlayer player)) return;
        record(player, "spawner/harvest", 18);
        repeat(player, "spawners", 2, 24);
    }

    public static void spawnerModified(Player user, ResourceLocation modifier) {
        if (!(user instanceof ServerPlayer player)) return;
        record(player, "spawner/modify", 15);
        if (MOD.equals(modifier.getNamespace())) {
            String id = modifier.getPath().replace("spawner/", "");
            if (id.startsWith("spawn_count") || id.startsWith("max_nearby")
                    || id.startsWith("player_range") || id.startsWith("spawn_range")) {
                record(player, "spawner/numeric", 12);
            }
        }
        repeat(player, "modifiers", 2, 32);
    }

    public static void spawnerEgg(Player user) {
        if (!(user instanceof ServerPlayer player)) return;
        record(player, "spawner/egg", 19);
    }

    public static void capturedEgg(ServerPlayer player) {
        record(player, "spawner/capturing", 20);
        repeat(player, "capturing", 3, 24);
    }

    public static void brewed(Player user, ItemStack stack) {
        if (!(user instanceof ServerPlayer player) || stack.isEmpty()) return;
        ResourceLocation id = BuiltInRegistries.POTION.getKey(PotionUtils.getPotion(stack));
        if (id != null && MOD.equals(id.getNamespace())) {
            record(player, "charm/brew", 13);
            String potion = id.getPath();
            if (potion.endsWith("fatigue") || potion.endsWith("sundering") || potion.endsWith("grievous")) {
                record(player, "brew/inversion", 12);
            } else if (potion.endsWith("knowledge")) {
                record(player, "brew/knowledge", 13);
            } else if (potion.endsWith("flying")) {
                record(player, "brew/flying", 15);
            }
            repeat(player, "brewing", 2, 26);
        }
    }

    public static void charmApplied(ServerPlayer player) {
        record(player, "charm/use", 16);
        repeat(player, "charms", 2, 32);
    }

    public static void fletched(Player user, ItemStack output) {
        if (!(user instanceof ServerPlayer player) || output.isEmpty()) return;
        record(player, "village/fletch", 15);
        String path = nativeItem(output);
        if (HARDWARE.contains(path)) record(player, "made/" + path, 8);
        repeat(player, "fletching", 2, 28);
    }

    public static void led(Player user, boolean release) {
        if (!(user instanceof ServerPlayer player)) return;
        record(player, release ? "garden/release" : "garden/capture", release ? 16 : 12);
        if (release) repeat(player, "husbandry", 3, 24);
    }

    static boolean qualifies(ServerPlayer player, String milestone) {
        if ("field/adventure".equals(milestone)) return has(player, "field/affix") || has(player, "field/gem");
        if (!milestone.startsWith("hardware/")) return has(player, milestone);
        String key = milestone.substring("hardware/".length());
        if (!HARDWARE.contains(key)) return false;
        Item item = BuiltInRegistries.ITEM.get(nativeId(key));
        return item != Items.AIR && qualifiesForItem(player, key, item);
    }

    private static boolean qualifiesForItem(ServerPlayer player, String key, Item item) {
        return has(player, "made/" + key) || has(player, "installed/" + key) || has(player, "infusion/" + key)
                || player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0 || player.getOffhandItem().is(item)
                || player.getInventory().items.stream().anyMatch(stack -> stack.is(item));
    }

    public static void discover(ServerPlayer player) {
        if (!GameplaySkillXp.eligible(player)) return;
        remember(player, "discovery");
        if (enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (state.enrolled) return;
        var change = AuramSkills.assign(player, SKILL);
        if (change == AuramSkills.Change.CHANGED || change == AuramSkills.Change.UNCHANGED) {
            state.enrolled = true;
            GameplaySkillXp.first(player, SKILL, "discovery", "chronicle", 13);
            profile.requestSave();
        }
    }

    private static void record(ServerPlayer player, String key, int firstXp) {
        if (!GameplaySkillXp.eligible(player)) return;
        if (!has(player, "discovery")) discover(player);
        remember(player, key);
        GameplaySkillXp.first(player, SKILL, "milestone", key, firstXp);
    }

    private static void repeat(ServerPlayer player, String activity, int xp, int limit) {
        GameplaySkillXp.repeated(player, SKILL, activity, xp, limit);
    }

    public static boolean has(ServerPlayer player, String key) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA).getBoolean(key);
    }

    private static void remember(ServerPlayer player, String key) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag notes = persisted.getCompound(DATA);
        if (notes.getBoolean(key)) return;
        notes.putBoolean(key, true);
        persisted.put(DATA, notes);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static final class Enrollment {
        private boolean enrolled;
        private transient boolean checkedNative;
    }
}
