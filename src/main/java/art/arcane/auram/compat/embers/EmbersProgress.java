package art.arcane.auram.compat.embers;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.rekindled.embers.RegistryManager;
import com.rekindled.embers.api.capabilities.EmbersCapabilities;
import com.rekindled.embers.api.augment.AugmentUtil;
import com.rekindled.embers.damage.DamageEmber;
import com.rekindled.embers.entity.AncientGolemEntity;
import com.rekindled.embers.recipe.AnvilAugmentRecipe;
import com.rekindled.embers.recipe.IDawnstoneAnvilRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.List;
import java.util.Set;

public final class EmbersProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "pyrosmith");
    private static final String MOD = "embers";
    private static final String DATA = "auram.pyrosmith";
    private static final String CODEX = "ancient_codex";

    private static final Set<String> WORKSHOP_CRAFTS = Set.of(
            "ancient_codex", "tinker_hammer", "atmospheric_gauge", "tinker_lens", "mechanical_core", "ember_bore",
            "excavation_buckets", "ember_activator", "ember_dial", "ember_emitter", "ember_receiver", "ember_relay",
            "mirror_relay", "copper_cell", "heat_exchanger", "melter", "stamper", "stamp_base", "mixer_centrifuge",
            "geologic_separator", "hearth_coil", "char_instiller", "atmospheric_bellows", "heat_insulation",
            "pressure_refinery", "mechanical_pump", "mini_boiler", "clockwork_attenuator", "crystal_cell",
            "ember_ejector", "beam_splitter", "copper_charger", "ember_siphon", "ember_jar", "ember_cartridge",
            "clockwork_axe", "clockwork_pickaxe", "grandhammer", "blazing_ray", "cinder_staff", "cinder_plinth",
            "alchemy_tablet", "alchemy_pedestal", "beam_cannon", "codebreaking_slate", "mnemonic_inscriber",
            "entropic_enumerator", "catalytic_plug", "ember_injector", "combustion_chamber", "catalysis_chamber",
            "ignem_reactor", "wildfire_stirling", "dawnstone_anvil", "automatic_hammer", "inferno_forge");
    private static final List<First> FIRSTS = List.of(
            new First("discovery", 20), new First("golem", 18), new First("clockwork", 14),
            new First("weapon", 14), new First("alchemy", 24), new First("anvil", 20), new First("forge", 30),
            new First("augment", 36));
    private static PlayerSection<Enrollment> enrollment;

    private EmbersProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Pyrosmith",
                "Refine Ember, solve alchemical transmutations, and temper gear in the Inferno Forge.",
                id(CODEX), 0xF6A332);
        CarriedGuideOpened.listen(stack -> stack.is(RegistryManager.ANCIENT_CODEX.get()),
                EmbersProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(EmbersProgress::onLogin);
        bus.addListener(EmbersProgress::onTick);
        bus.addListener(EmbersProgress::onCraft);
        bus.addListener(EventPriority.LOWEST, EmbersProgress::onDamage);
        bus.addListener(EventPriority.LOWEST, EmbersProgress::onDeath);
        EmbersAdaptations.install();
        CodexDiscovery.register();
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("pyrosmith_enrollment", Enrollment.class, Enrollment::new);
        EmbersAdaptations.register(registrar);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD, path);
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) reconcile(player);
    }

    private static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player
                && player.tickCount % 40 == 0 && discovered(player)) {
            enroll(player);
        }
    }

    private static void reconcile(ServerPlayer player) {
        if (!discovered(player) && GameplaySkillXp.eligible(player)) {
            // The native Codex persists checked pages from the book and its lookup shortcuts.
            boolean checkedPage = player.getCapability(EmbersCapabilities.RESEARCH_CAPABILITY)
                    .map(research -> research.getCheckmarks().containsValue(true)).orElse(false);
            if (checkedPage) mark(player, "discovery");
        }
        if (discovered(player)) enroll(player);
    }

    static boolean carriesCodex(Player player) {
        if (player.getOffhandItem().is(RegistryManager.ANCIENT_CODEX.get())) return true;
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            if (player.getInventory().getItem(slot).is(RegistryManager.ANCIENT_CODEX.get())) return true;
        }
        return false;
    }

    static void openedCodex(ServerPlayer player) {
        if (GameplaySkillXp.eligible(player) && carriesCodex(player)) discover(player);
    }

    private static void discover(ServerPlayer player) {
        if (discovered(player)) return;
        mark(player, "discovery");
        enroll(player);
    }

    static boolean discovered(ServerPlayer player) {
        return has(player, "discovery");
    }

    private static void enroll(ServerPlayer player) {
        if (!GameplaySkillXp.eligible(player) || enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (state.processed) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            state.processed = true;
            profile.requestSave();
            for (First first : FIRSTS) if (has(player, first.flag)) first.pay(player);
        }
    }

    private static void onDamage(LivingDamageEvent event) {
        if (event.getAmount() <= 0 || event.getEntity().level().isClientSide()) return;
        var source = event.getSource();
        if (event.getEntity() instanceof ServerPlayer victim && source.getEntity() instanceof AncientGolemEntity
                && GameplaySkillXp.eligible(victim)) {
            discover(victim);
        }
        if (!(source.getEntity() instanceof ServerPlayer attacker) || !GameplaySkillXp.eligible(attacker)) return;
        if (event.getEntity() instanceof AncientGolemEntity && source.getDirectEntity() == attacker
                && source.is(DamageTypes.PLAYER_ATTACK)) {
            discover(attacker);
        }
        if (discovered(attacker) && source instanceof DamageEmber && event.getEntity() instanceof Enemy) {
            GameplaySkillXp.repeated(attacker, SKILL, "ember_combat", 7, 105);
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !active(player)) return;
        if (event.getEntity() instanceof AncientGolemEntity) {
            achieved(player, "golem");
            GameplaySkillXp.repeated(player, SKILL, "golem_hunt", 12, 120);
        } else if (event.getEntity() instanceof Enemy
                && event.getSource().getDirectEntity() == player
                && player.getMainHandItem().is(RegistryManager.TYRFING.get())) {
            achieved(player, "tyrfing");
            GameplaySkillXp.repeated(player, SKILL, "tyrfing", 9, 120);
        }
    }

    private static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !active(player)) return;
        var item = BuiltInRegistries.ITEM.getKey(event.getCrafting().getItem());
        if (MOD.equals(item.getNamespace()) && WORKSHOP_CRAFTS.contains(item.getPath())) {
            GameplaySkillXp.first(player, SKILL, "workshop", item.getPath(), 9);
        }
    }

    public static boolean active(ServerPlayer player) {
        return GameplaySkillXp.eligible(player) && discovered(player);
    }

    public static void poweredUse(ServerPlayer player, boolean clockwork) {
        String activity = clockwork ? "clockwork" : "weapon";
        achieved(player, activity);
        GameplaySkillXp.repeated(player, SKILL, activity, clockwork ? 3 : 4, clockwork ? 105 : 80);
    }

    public static void collectedAlchemy(ServerPlayer player, ItemStack output) {
        if (!active(player) || output.isEmpty() || output.is(RegistryManager.ALCHEMICAL_WASTE.get())) return;
        achieved(player, "alchemy");
        if (output.is(RegistryManager.WILDFIRE_CORE.get())) mark(player, "wildfire");
        GameplaySkillXp.repeated(player, SKILL, "transmutation", 16, 160);
    }

    public static void tempered(ServerPlayer player) {
        if (!active(player)) return;
        mark(player, "tempered");
        achieved(player, "forge");
        GameplaySkillXp.repeated(player, SKILL, "inferno_forge", 19, 150);
    }

    public static void finishedAnvil(ServerPlayer player, IDawnstoneAnvilRecipe recipe) {
        if (!active(player)) return;
        achieved(player, "anvil");
        if (recipe instanceof AnvilAugmentRecipe augment && augment.augment.countTowardsTotalLevel()) {
            achieved(player, "augment");
        }
        GameplaySkillXp.repeated(player, SKILL, "dawnstone_anvil", 14, 140);
    }

    private static void achieved(ServerPlayer player, String key) {
        if (has(player, key)) return;
        mark(player, key);
        for (First first : FIRSTS) if (first.flag.equals(key)) first.pay(player);
    }

    static boolean evidence(ServerPlayer player, String milestone) {
        if (has(player, milestone)) return true;
        if ("tempered".equals(milestone) && hasTemperedGear(player)) {
            mark(player, milestone);
            return true;
        }
        return false;
    }

    private static boolean hasTemperedGear(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var stack = inventory.getItem(slot);
            if (!stack.isEmpty() && AugmentUtil.hasHeat(stack) && AugmentUtil.getLevel(stack) > 0) return true;
        }
        return false;
    }

    static boolean has(ServerPlayer player, String flag) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA).getBoolean(flag);
    }

    private static void mark(ServerPlayer player, String flag) {
        var root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag progress = persisted.getCompound(DATA);
        progress.putBoolean(flag, true);
        persisted.put(DATA, progress);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private record First(String flag, int xp) {
        void pay(ServerPlayer player) {
            GameplaySkillXp.first(player, SKILL, flag, flag, xp);
        }
    }

    public static final class Enrollment {
        private boolean processed;
    }
}
