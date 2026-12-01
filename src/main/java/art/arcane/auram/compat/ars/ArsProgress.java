package art.arcane.auram.compat.ars;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.github.minecraftschurlimods.arsmagicalegacy.api.ArsMagicaAPI;
import com.github.minecraftschurlimods.arsmagicalegacy.api.event.PlayerLevelUpEvent;
import com.github.minecraftschurlimods.arsmagicalegacy.api.ritual.Ritual;
import com.github.minecraftschurlimods.arsmagicalegacy.common.block.inscriptiontable.InscriptionTableBlock;
import com.github.minecraftschurlimods.arsmagicalegacy.common.entity.Projectile;
import com.github.minecraftschurlimods.arsmagicalegacy.common.entity.WaterGuardian;
import com.github.minecraftschurlimods.arsmagicalegacy.common.init.AMStats;
import com.github.minecraftschurlimods.arsmagicalegacy.common.spell.EtheriumSpellIngredient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Set;

/** Connects Ars Magica: Legacy's personal actions and persisted progress to the Journal. */
public final class ArsProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "archmage");
    public static final ResourceLocation ICON = id("occulus");
    public static final String ALTAR_ORIGIN = "auram.archmage_altar_power";
    private static final String DATA = "auram.archmage";
    private static final String MOD = "arsmagicalegacy";
    private static final String BOOK = MOD + ":arcane_compendium";
    private static final ResourceLocation PATCHOULI_BOOK = ResourceLocation.fromNamespaceAndPath("patchouli", "guide_book");
    private static final Set<String> WORKSTATIONS = Set.of("occulus", "inscription_table", "altar_core", "obelisk");
    private static final Set<String> RESULTS = Set.of("crystal_wrench", "spell_book", "magitech_goggles",
            "spell_parchment", "purified_vinteum_dust", "arcane_ash", "inscription_table_upgrade_tier_1",
            "inscription_table_upgrade_tier_2", "inscription_table_upgrade_tier_3", "mage_chestplate",
            "battlemage_chestplate");
    private static final Set<String> GUARDIANS = Set.of("water", "earth", "air", "arcane", "life", "ice",
            "nature", "lightning", "fire", "ender");
    private static final Set<String> PRACTICE_EFFECTS = Set.of("dig", "light", "physical_damage", "heal", "shield",
            "water_breathing", "frost_damage", "fire_damage", "lightning_damage", "drowning_damage", "magic_damage",
            "harvest", "grow", "recall", "flight", "rift", "regeneration", "reflect", "dispel", "falling_star",
            "blizzard", "fire_rain", "prosperity", "ender_intervention", "divine_intervention", "mana_blast");
    private static PlayerSection<Enrollment> enrollment;

    private ArsProgress() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD, path);
    }

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Archmage", "Design spells, study the affinities, and overcome the Guardians.",
                ICON, 0x297C85);
        CarriedGuideOpened.listen(ArsProgress::isBook, ArsProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(ArsProgress::onLogin);
        bus.addListener(ArsProgress::onTick);
        bus.addListener(ArsProgress::onCraft);
        bus.addListener(ArsProgress::onSmelt);
        bus.addListener(ArsProgress::onPickup);
        bus.addListener(ArsProgress::onLevel);
        bus.addListener(ArsProgress::onAdvancement);
        bus.addListener(EventPriority.LOWEST, ArsProgress::onPlace);
        bus.addListener(EventPriority.LOWEST, ArsProgress::onUseItem);
        bus.addListener(EventPriority.LOWEST, ArsProgress::onUseBlock);
        bus.addListener(EventPriority.LOWEST, ArsProgress::onDeath);
        ArsAdaptations.install();
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("archmage_enrollment", Enrollment.class, Enrollment::new);
        ArsAdaptations.register(registrar);
    }

    static boolean isBook(ItemStack stack) {
        return PATCHOULI_BOOK.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                && stack.getTag() != null && BOOK.equals(stack.getTag().getString("patchouli:book"));
    }

    private static boolean isWorkshop(ResourceLocation key) {
        return MOD.equals(key.getNamespace()) && WORKSTATIONS.contains(key.getPath());
    }

    private static boolean isFormula(ItemStack stack) {
        return stack.is(BuiltInRegistries.ITEM.get(id("spell_recipe"))) && stack.getTag() != null
                && stack.getTag().contains(MOD + ":spell");
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) reconcile(player);
    }

    private static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player
                && player.tickCount % 40 == 0) reconcile(player);
    }

    private static void reconcile(ServerPlayer player) {
        if (!GameplaySkillXp.eligible(player) || enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null || profile.section(enrollment).processed) return;
        if (discovered(player) || magicLevel(player) > 0 || knownCast(player)
                || isBook(player.getMainHandItem()) || isBook(player.getOffhandItem())) {
            discover(player);
            return;
        }
        for (ItemStack stack : player.getInventory().items) {
            if (isBook(stack) || isWorkshop(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
                discover(player);
                return;
            }
        }
    }

    private static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && isBook(event.getItemStack())) discover(player);
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var state = event.getLevel().getBlockState(event.getPos());
        if (isWorkshop(BuiltInRegistries.BLOCK.getKey(state.getBlock()))) discover(player);
        if (state.getBlock() instanceof InscriptionTableBlock && state.getValue(InscriptionTableBlock.TIER) == 3) {
            milestone(player, "master_table", "table", 15);
        }
        if (state.is(net.minecraft.world.level.block.Blocks.LECTERN) && isFormula(event.getItemStack())) {
            inscribed(player, event.getItemStack());
        }
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && isWorkshop(BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()))) discover(player);
    }

    private static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) crafted(player, event.getCrafting());
    }

    private static void onSmelt(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) crafted(player, event.getSmelting());
    }

    private static void crafted(ServerPlayer player, ItemStack result) {
        if (!GameplaySkillXp.eligible(player)) return;
        var key = BuiltInRegistries.ITEM.getKey(result.getItem());
        if (isBook(result)) {
            milestone(player, "compendium", "workshop", 10);
        } else if (isWorkshop(key)) {
            milestone(player, "workshop/" + key.getPath(), "workshop", 10);
        } else if (key.equals(id("affinity_essence")) && result.getCount() >= 2) {
            milestone(player, "duplicate_essence", "essences", 16);
        } else if (discovered(player) && MOD.equals(key.getNamespace()) && RESULTS.contains(key.getPath())) {
            GameplaySkillXp.first(player, SKILL, "workshop", key.getPath(), 8);
        }
    }

    private static void onPickup(PlayerEvent.ItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        ItemStack stack = event.getStack();
        if (isBook(stack) || isWorkshop(BuiltInRegistries.ITEM.getKey(stack.getItem()))) discover(player);
        if (!event.getOriginalEntity().getPersistentData().contains(ALTAR_ORIGIN)) return;
        milestone(player, "altar", "spellcraft", 24);
        if (event.getOriginalEntity().getPersistentData().getInt(ALTAR_ORIGIN) >= 12) {
            milestone(player, "advanced_altar", "spellcraft", 20);
        }
        var spell = ArsMagicaAPI.get().getSpellHelper().getSpell(stack);
        if (spell.shapeGroups().stream().filter(group -> !group.parts().isEmpty()).limit(2).count() == 2) {
            milestone(player, "multi_shape", "spellcraft", 16);
        }
        if (spell.recipe().stream().anyMatch(EtheriumSpellIngredient.class::isInstance)) {
            milestone(player, "etherium_spell", "spellcraft", 20);
        }
        GameplaySkillXp.repeated(player, SKILL, "spellcraft", 12, 120);
    }

    private static void onLevel(PlayerLevelUpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && GameplaySkillXp.eligible(player)) {
            discover(player);
            GameplaySkillXp.first(player, SKILL, "native_level", Integer.toString(event.getLevel()), 5);
        }
    }

    private static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        var key = event.getAdvancement().getId();
        if (MOD.equals(key.getNamespace()) && key.getPath().startsWith("book/") && !key.getPath().equals("book/root")) {
            discover(player);
            GameplaySkillXp.first(player, SKILL, "study", key.getPath(), 8);
        }
    }

    public static void cast(ServerPlayer player, boolean continuous) {
        if (!GameplaySkillXp.eligible(player)) return;
        milestone(player, "cast", "casting", 18);
        GameplaySkillXp.repeated(player, SKILL, "casting", continuous ? 1 : 4, 96);
    }

    public static void effect(ServerPlayer player, ResourceLocation component, Entity delivery) {
        if (!GameplaySkillXp.eligible(player) || component == null || !MOD.equals(component.getNamespace())) return;
        if (delivery instanceof Projectile) milestone(player, "projectile_hit", "effects", 12);
        if (PRACTICE_EFFECTS.contains(component.getPath())) {
            milestone(player, "effect/" + component.getPath(), "effects", 10);
        }
    }

    public static void ritual(ServerPlayer player, Ritual ritual) {
        if (!GameplaySkillXp.eligible(player)) return;
        var key = player.serverLevel().registryAccess().registryOrThrow(Ritual.REGISTRY_KEY).getKey(ritual);
        if (key != null && MOD.equals(key.getNamespace())) milestone(player, "ritual/" + key.getPath(), "rites", 22);
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player) guardianDefeated(player, event.getEntity());
    }

    public static void guardianDefeated(ServerPlayer player, Entity target) {
        if (!GameplaySkillXp.eligible(player)) return;
        String guardian = guardian(target);
        if (guardian == null) return;
        milestone(player, "guardian/" + guardian, "guardians", 32);
        mark(player, "guardian");
        GameplaySkillXp.repeated(player, SKILL, "guardians", 14, 84);
    }

    static String guardian(Entity target) {
        var key = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        String path = key.getPath();
        if (!MOD.equals(key.getNamespace()) || !path.endsWith("_guardian")
                || target instanceof WaterGuardian water && water.isClone()) return null;
        String affinity = path.substring(0, path.length() - "_guardian".length());
        return GUARDIANS.contains(affinity) ? affinity : null;
    }

    public static void inscribed(ServerPlayer player, ItemStack formula) {
        if (isFormula(formula)) milestone(player, "inscription", "inscription", 14);
    }

    public static void linked(ServerPlayer player) {
        milestone(player, "etherium_link", "etherium", 16);
    }

    private static void milestone(ServerPlayer player, String flag, String source, int xp) {
        if (!GameplaySkillXp.eligible(player)) return;
        mark(player, flag);
        discover(player);
        GameplaySkillXp.first(player, SKILL, source, flag, xp);
    }

    public static void discover(ServerPlayer player) {
        if (!GameplaySkillXp.eligible(player)) return;
        mark(player, "discovery");
        if (enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (state.processed) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            state.processed = true;
            profile.requestSave();
            GameplaySkillXp.first(player, SKILL, "discovery", "compendium", 20);
        }
    }

    public static boolean hasMadeAndCastSpell(ServerPlayer player) {
        return has(player, "altar") && evidence(player, "cast");
    }

    public static boolean hasAdvancedEtheriumWorkshop(ServerPlayer player) {
        return hasMadeAndCastSpell(player) && has(player, "advanced_altar") && has(player, "etherium_link");
    }

    static boolean discovered(ServerPlayer player) {
        return has(player, "discovery");
    }

    static boolean has(ServerPlayer player, String flag) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA).getBoolean(flag);
    }

    static boolean evidence(ServerPlayer player, String flag) {
        if (has(player, flag)) return true;
        return switch (flag) {
            case "native_magic" -> magicLevel(player) > 0;
            case "native_level_10" -> magicLevel(player) >= 10;
            case "native_level_20" -> magicLevel(player) >= 20;
            case "native_level_40" -> magicLevel(player) >= 40;
            case "cast" -> knownCast(player);
            case "affinity" -> ArsMagicaAPI.get().getAffinityRegistry().getKeys().stream()
                    .filter(key -> !key.equals(id("none")))
                    .anyMatch(key -> ArsMagicaAPI.get().getAffinityHelper().getAffinityDepthOrElse(player, key, 0) >= .05);
            default -> flag.startsWith("learn/")
                    && ArsMagicaAPI.get().getSkillHelper().knows(player, id(flag.substring("learn/".length())));
        };
    }

    private static int magicLevel(ServerPlayer player) {
        return ArsMagicaAPI.get().getMagicHelper().getLevel(player);
    }

    private static boolean knownCast(ServerPlayer player) {
        return player.getStats().getValue(Stats.CUSTOM, AMStats.SPELL_CAST.get()) > 0;
    }

    private static void mark(ServerPlayer player, String flag) {
        var root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag progress = persisted.getCompound(DATA);
        if (progress.getBoolean(flag)) return;
        progress.putBoolean(flag, true);
        persisted.put(DATA, progress);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    public static final class Enrollment {
        private boolean processed;
    }
}
