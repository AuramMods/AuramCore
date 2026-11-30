package art.arcane.auram.compat.arsnouveau;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.hollingsworth.arsnouveau.api.event.SpellDamageEvent;
import com.hollingsworth.arsnouveau.api.registry.GlyphRegistry;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.SpellContext;
import com.hollingsworth.arsnouveau.common.entity.WildenChimera;
import com.hollingsworth.arsnouveau.common.items.SpellBook;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class NouveauProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "nouveoua");
    public static final ResourceLocation ICON = id("novice_spell_book");
    private static final ResourceLocation NOTEBOOK = id("worn_notebook");
    private static final String DATA = "auram.nouveoua";
    private static final Set<String> STARTERS = Set.of("novice_spell_book", "apprentice_spell_book", "archmage_spell_book",
            "scribes_table", "imbuement_chamber", "enchanting_apparatus", "ritual_brazier");
    private static final Map<String, String> ADVANCEMENTS = Map.ofEntries(
            Map.entry("novice_spell_book", "book/novice"), Map.entry("apprentice_spell_book", "book/apprentice"),
            Map.entry("archmage_spell_book", "book/archmage"), Map.entry("imbuement_chamber", "built/imbuement_chamber"),
            Map.entry("enchanting_apparatus", "built/enchanting_apparatus"), Map.entry("ritual_brazier", "built/ritual_brazier"),
            Map.entry("create_portal", "portal"));
    private static PlayerSection<Enrollment> enrollment;

    private NouveauProgress() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("ars_nouveau", path);
    }

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Nouveoua", "Write living spells, route Source, and practice the rites of Archwood.",
                ICON, 0x68DBDC);
        CarriedGuideOpened.listen(NouveauProgress::notebook, NouveauProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(NouveauProgress::onEquipment);
        bus.addListener(NouveauProgress::onCraft);
        bus.addListener(NouveauProgress::onAdvancement);
        bus.addListener(NouveauProgress::onLogin);
        bus.addListener(NouveauProgress::onTick);
        bus.addListener(NouveauProgress::onDamage);
        bus.addListener(EventPriority.LOWEST, NouveauProgress::onDeath);
        NouveouaAdaptations.listen(bus);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("nouveoua_enrollment", Enrollment.class, Enrollment::new);
        NouveouaAdaptations.register(registrar);
    }

    private static boolean notebook(ItemStack stack) {
        return NOTEBOOK.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    private static boolean starter(ResourceLocation key) {
        return "ars_nouveau".equals(key.getNamespace()) && STARTERS.contains(key.getPath());
    }

    private static void onEquipment(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot().getType() == EquipmentSlot.Type.HAND
                && !has(player, "discovery") && notebook(event.getTo())) discover(player);
    }

    private static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var key = BuiltInRegistries.ITEM.getKey(event.getCrafting().getItem());
        if (starter(key)) receipt(player, "made/" + key.getPath(), "workbench", 8);
    }

    private static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        var key = event.getAdvancement().getId();
        if (event.getEntity() instanceof ServerPlayer player && "ars_nouveau".equals(key.getNamespace())) {
            String milestone = ADVANCEMENTS.get(key.getPath());
            if (milestone != null) advancement(player, milestone);
        }
    }

    private static void advancement(ServerPlayer player, String milestone) {
        if (milestone.equals("portal")) receipt(player, milestone, "portals", 18);
        else if (milestone.startsWith("book/")) receipt(player, milestone, "spellbooks", 10);
        else discover(player);
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && GameplaySkillXp.eligible(player)) reconcile(player);
    }

    private static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player
                && player.tickCount % 40 == 0 && GameplaySkillXp.eligible(player)) reconcile(player);
    }

    private static void reconcile(ServerPlayer player) {
        var profile = AuramAdapt.profile(player);
        if (profile == null || enrollment == null) return;
        var state = profile.section(enrollment);
        if (!state.checkedAdvancements) {
            for (var entry : ADVANCEMENTS.entrySet()) {
                var advancement = player.server.getAdvancements().getAdvancement(id(entry.getKey()));
                if (advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone()) {
                    advancement(player, entry.getValue());
                }
            }
            state.checkedAdvancements = true;
        }
        if (!has(player, "discovery") && (notebook(player.getMainHandItem()) || notebook(player.getOffhandItem())
                || starter(BuiltInRegistries.ITEM.getKey(player.getOffhandItem().getItem()))
                || player.getInventory().items.stream().anyMatch(stack -> starter(BuiltInRegistries.ITEM.getKey(stack.getItem()))))) {
            discover(player);
        }

        CapabilityRegistry.getPlayerDataCap(player).ifPresent(cap -> {
            // The mod replaces the glyph collection on deserialize. Only revisit glyph IDs when the
            // learned collection changes; loading a persisted profile follows the same path.
            var glyphs = cap.getKnownGlyphs();
            if (state.glyphSource != glyphs || state.glyphCount != glyphs.size()) {
                state.glyphSource = glyphs;
                state.glyphCount = glyphs.size();
                var starting = GlyphRegistry.getDefaultStartingSpells();
                for (var glyph : glyphs) {
                    var key = glyph.getRegistryName();
                    if ("ars_nouveau".equals(key.getNamespace()) && !starting.contains(glyph)) {
                        receipt(player, "glyph/" + key.getPath(), "glyph_study", 10);
                        receipt(player, "glyph", "glyph_study", 6);
                    }
                }
            }
            if (!has(player, "bound") && !cap.getUnlockedFamiliars().isEmpty()) {
                receipt(player, "bound", "familiars", 14);
            }
            if (!has(player, "familiar") && cap.getLastSummonedFamiliar() != null) {
                receipt(player, "familiar", "familiars", 18);
            }
        });
        if (has(player, "discovery")) discover(player);
    }

    public static void discover(ServerPlayer player) {
        if (!GameplaySkillXp.eligible(player)) return;
        remember(player, "discovery");
        if (enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (state.processed) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            state.processed = true;
            profile.requestSave();
            GameplaySkillXp.first(player, SKILL, "discovery", "notebook_opened", 15);
        }
    }

    public static ServerPlayer bookCaster(SpellContext context) {
        if (!context.getCasterTool().isEmpty() && context.getCasterTool().getItem() instanceof SpellBook
                && context.getCaster().getCasterType() == SpellContext.CasterType.PLAYER
                && context.getUnwrappedCaster() instanceof ServerPlayer player && GameplaySkillXp.eligible(player)) {
            return player;
        }
        return null;
    }

    public static void spentMana(ServerPlayer player, double spent) {
        if (spent <= 0) return;
        receipt(player, "cast", "spellwork", 12);
        GameplaySkillXp.repeated(player, SKILL, "spellwork", 2 + (int) Math.min(4, spent / 25), 60);
    }

    private static void onDamage(SpellDamageEvent.Post event) {
        var player = bookCaster(event.context);
        if (player != null && event.target instanceof Enemy && event.damage > 0) {
            receipt(player, "combat", "battle_glyphs", 14);
            GameplaySkillXp.repeated(player, SKILL, "battle_glyphs", 3, 45);
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof WildenChimera && event.getSource().getEntity() instanceof ServerPlayer player) {
            receipt(player, "chimera", "wilden", 30);
        }
    }

    public static ServerPlayer online(Level level, UUID playerId) {
        return playerId != null && level instanceof ServerLevel server
                ? server.getServer().getPlayerList().getPlayer(playerId) : null;
    }

    public static void apparatusCompleted(Level level, UUID playerId, ItemStack output) {
        var player = online(level, playerId);
        if (!GameplaySkillXp.eligible(player) || output.isEmpty()) return;
        var key = BuiltInRegistries.ITEM.getKey(output.getItem());
        receipt(player, "apparatus", "apparatus", 14);
        if (key.equals(id("magebloom_crop"))) receipt(player, "bloom", "apparatus", 14);
        GameplaySkillXp.first(player, SKILL, "apparatus_product", key.toString(), 6);
        GameplaySkillXp.repeated(player, SKILL, "apparatus", 6, 60);
    }

    public static void ritualCompleted(Level level, UUID playerId, ResourceLocation ritual) {
        var player = online(level, playerId);
        if (!GameplaySkillXp.eligible(player) || !"ars_nouveau".equals(ritual.getNamespace())) return;
        receipt(player, "ritual/" + ritual.getPath(), "rituals", 16);
        GameplaySkillXp.repeated(player, SKILL, "rituals", 5, 50);
    }

    private static void receipt(ServerPlayer player, String flag, String activity, int xp) {
        if (!GameplaySkillXp.eligible(player)) return;
        discover(player);
        remember(player, flag);
        GameplaySkillXp.first(player, SKILL, activity, flag, xp);
    }

    public static boolean has(ServerPlayer player, String flag) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA).getBoolean(flag);
    }

    private static void remember(ServerPlayer player, String flag) {
        var root = player.getPersistentData();
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        var progress = persisted.getCompound(DATA);
        if (!progress.getBoolean(flag)) {
            progress.putBoolean(flag, true);
            persisted.put(DATA, progress);
            root.put(Player.PERSISTED_NBT_TAG, persisted);
        }
    }

    public static final class Enrollment {
        private boolean processed;
        private transient boolean checkedAdvancements;
        private transient Iterable<AbstractSpellPart> glyphSource;
        private transient int glyphCount;
    }
}
