package art.arcane.auram.compat.malum;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.sammy.malum.common.capability.MalumPlayerDataCapability;
import com.sammy.malum.common.item.spirit.SpiritShardItem;
import com.sammy.malum.registry.common.DamageTypeRegistry;
import com.sammy.malum.registry.common.item.ItemRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Set;

/** Server-side enrollment and personal evidence for the Malum Journal. */
public final class MalumProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "malyk");
    private static final String DATA = "auram.malyk";
    private static final String MOD = "malum";

    private static final Set<String> MACHINES = Set.of(
            "spirit_altar", "spirit_crucible", "spirit_catalyzer",
            "runic_workbench", "weavers_workbench", "repair_pylon", "runewood_totem_base",
            "soulwood_totem_base", "runewood_obelisk", "brilliant_obelisk", "the_device", "the_vessel", "void_depot");
    private static final Set<String> PROGRESSION = Set.of(
            "crude_scythe", "processed_soulstone", "soul_stained_steel_scythe", "soul_stained_steel_ingot", "spirit_pouch",
            "spirit_fabric", "eldritch_spirit", "umbral_spirit", "soul_of_a_scythe", "runewood_tablet",
            "soulwood_tablet", "iron_impetus", "alchemical_impetus", "tuning_fork", "totemic_staff",
            "spectral_lens", "spectral_optic", "hallowed_gold_ingot", "rotting_essence", "living_flesh",
            "alchemical_calx", "malignant_lead", "null_slate", "void_salts", "mnemonic_fragment",
            "auric_embers", "malignant_pewter_ingot", "mnemonic_hex_staff", "staff_of_the_auric_flame",
            "erosion_scepter", "catalyst_lobber", "tyrving", "edge_of_deliverance", "encyclopedia_esoterica");

    private static PlayerSection<Enrollment> enrollment;

    private MalumProgress() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD, path);
    }

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Malyk",
                "Harvest spirits, practice arcana, and trace Malum's rites into the Void.",
                id("encyclopedia_arcana"), 0x555060);
        CarriedGuideOpened.listen(stack -> stack.is(ItemRegistry.ENCYCLOPEDIA_ARCANA.get())
                || stack.is(ItemRegistry.ENCYCLOPEDIA_ESOTERICA.get()),
                MalumProgress::openedBook);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(MalumProgress::onLogin);
        bus.addListener(MalumProgress::onTick);
        bus.addListener(MalumProgress::onPickup);
        bus.addListener(MalumProgress::onCraft);
        bus.addListener(MalumProgress::onSmelt);
        bus.addListener(EventPriority.LOWEST, MalumProgress::onPlace);
        bus.addListener(EventPriority.LOWEST, MalumProgress::onDeath);
        MalumAdaptations.install();
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("malyk_enrollment", Enrollment.class, Enrollment::new);
        MalumAdaptations.register(registrar);
    }

    /** Core apparatus and resources that demonstrate progress rather than ambient world generation. */
    private static boolean progressionItem(ItemStack stack) {
        if (stack.getItem() instanceof SpiritShardItem) return true;
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return MOD.equals(key.getNamespace()) && (MACHINES.contains(key.getPath()) || PROGRESSION.contains(key.getPath()));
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
        boolean started = discovered(player)
                || player.getStats().getValue(Stats.ITEM_USED, ItemRegistry.ENCYCLOPEDIA_ARCANA.get()) > 0
                || player.getStats().getValue(Stats.ITEM_USED, ItemRegistry.ENCYCLOPEDIA_ESOTERICA.get()) > 0;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.getItem() instanceof SpiritShardItem) {
                discover(player);
                observedSpirit(player);
                return;
            }
            started |= progressionItem(stack);
        }
        if (started) discover(player);
    }

    private static void onPickup(PlayerEvent.ItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !progressionItem(event.getStack())) return;
        discover(player);
        if (event.getStack().getItem() instanceof SpiritShardItem) observedSpirit(player);
    }

    private static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) crafted(player, event.getCrafting());
    }

    private static void onSmelt(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) crafted(player, event.getSmelting());
    }

    private static void crafted(ServerPlayer player, ItemStack output) {
        if (!GameplaySkillXp.eligible(player)
                || !(progressionItem(output) || output.is(ItemRegistry.ENCYCLOPEDIA_ARCANA.get()))) return;
        discover(player);
        var key = BuiltInRegistries.ITEM.getKey(output.getItem());
        GameplaySkillXp.first(player, SKILL, "workshop", key.toString(), 9);
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var key = BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock());
        if (MOD.equals(key.getNamespace()) && MACHINES.contains(key.getPath())) discover(player);
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && event.getEntity() instanceof Enemy
                && (event.getSource().is(DamageTypeRegistry.SCYTHE_MELEE) || event.getSource().is(DamageTypeRegistry.SCYTHE_SWEEP))) {
            performed(player, Fieldwork.REAP);
        }
    }

    public static void openedBook(ServerPlayer player) {
        discover(player);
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
            GameplaySkillXp.first(player, SKILL, "discovery", "arcana", 20);
            for (var activity : Fieldwork.values()) {
                if (has(player, activity.key)) activity.first(player);
            }
        }
    }

    public static void contraption(Player actor) {
        if (actor instanceof ServerPlayer player) discover(player);
    }

    public static void spiritCollected(Player actor, ItemStack spirit) {
        if (actor instanceof ServerPlayer player && spirit.getItem() instanceof SpiritShardItem) performed(player, Fieldwork.SPIRIT);
    }

    private static void observedSpirit(ServerPlayer player) {
        if (GameplaySkillXp.eligible(player) && !has(player, Fieldwork.SPIRIT.key)) {
            mark(player, Fieldwork.SPIRIT.key);
            Fieldwork.SPIRIT.first(player);
        }
    }

    static boolean evidence(ServerPlayer player, String key) {
        return "umbral".equals(key) ? MalumPlayerDataCapability.getCapability(player).hasBeenRejected : has(player, key);
    }

    public static void performed(ServerPlayer player, Fieldwork activity) {
        if (!GameplaySkillXp.eligible(player)) return;
        discover(player);
        if (!has(player, activity.key)) {
            mark(player, activity.key);
            activity.first(player);
        }
        GameplaySkillXp.repeated(player, SKILL, activity.key, activity.repeatXp, activity.windowLimit);
    }

    public static void completed(ServerPlayer player, Fieldwork activity, ItemStack output) {
        if (!GameplaySkillXp.eligible(player) || output.isEmpty()) return;
        performed(player, activity);
        var key = BuiltInRegistries.ITEM.getKey(output.getItem());
        if (MOD.equals(key.getNamespace())) mark(player, "made/" + key.getPath());
    }

    static boolean discovered(ServerPlayer player) {
        return has(player, "discovery");
    }

    static boolean has(ServerPlayer player, String flag) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA).getBoolean(flag);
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

    public enum Fieldwork {
        SPIRIT("spirit", 12, 3, 90),
        REAP("reap", 18, 7, 105),
        INFUSION("infusion", 22, 13, 156),
        FOCUSING("focusing", 24, 15, 150),
        RUNEWORK("runework", 18, 10, 120),
        RITE("rite", 18, 11, 110),
        ELDRITCH_RITE("eldritch_rite", 24, 14, 112),
        WELL("well", 26, 16, 128),
        WARD("ward", 12, 0, 0);

        final String key;
        final int firstXp;
        final int repeatXp;
        final int windowLimit;

        Fieldwork(String key, int firstXp, int repeatXp, int windowLimit) {
            this.key = key;
            this.firstXp = firstXp;
            this.repeatXp = repeatXp;
            this.windowLimit = windowLimit;
        }

        void first(ServerPlayer player) {
            GameplaySkillXp.first(player, SKILL, key, key, firstXp);
        }
    }

    public static final class Enrollment {
        private boolean processed;
    }
}
