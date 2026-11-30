package art.arcane.auram.compat.arcanearchives;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.aranaira.arcanearchives.ArcaneArchives;
import com.aranaira.arcanearchives.config.ArchiveConfig;
import com.aranaira.arcanearchives.crafting.GemCuttersTableMenu;
import com.aranaira.arcanearchives.network.ArchiveDeviceBlockEntity;
import com.aranaira.arcanearchives.network.ArchiveNetworks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.Set;
import java.util.UUID;

public final class ArchiveProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "archival");
    public static final ResourceLocation ICON = ArcaneArchives.id("manifest");
    private static final String DATA = "auram.archival";
    private static final Set<String> STARTERS = Set.of("radiant_resonator", "gemcutters_table", "radiant_chest",
            "radiant_crafting_table", "manifest", "radiant_trove", "radiant_tank");
    private static final Set<String> ADVANCEMENTS = Set.of("resonator", "gemcutters_table", "chest", "workbench", "manifest", "trove", "tank");
    private static PlayerSection<Enrollment> enrollment;

    private ArchiveProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Archival",
                "Grow Radiant Quartz, enter the cuttings in your Manifest, and commission a working Archive.",
                ICON, 0xCFA2F0);
        CarriedGuideOpened.listen(ArchiveProgress::guide, ArchiveProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(ArchiveProgress::onEquipmentChanged);
        bus.addListener(ArchiveProgress::onCraft);
        bus.addListener(ArchiveProgress::onAdvancement);
        bus.addListener(ArchiveProgress::onLogin);
        bus.addListener(ArchiveProgress::onTick);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("archival_enrollment", Enrollment.class, Enrollment::new);
        ArchiveAdaptations.register(registrar);
    }

    private static boolean guide(ItemStack stack) {
        return stack.is(ArcaneArchives.TOME_OF_ARCANA.get());
    }

    private static boolean starter(ResourceLocation id) {
        return ArcaneArchives.ID.equals(id.getNamespace()) && STARTERS.contains(id.getPath());
    }

    private static void onEquipmentChanged(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot().getType() == EquipmentSlot.Type.HAND
                && !has(player, "discovery") && guide(event.getTo())) discover(player);
    }

    private static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        var id = event.getAdvancement().getId();
        if (event.getEntity() instanceof ServerPlayer player
                && ArcaneArchives.ID.equals(id.getNamespace()) && ADVANCEMENTS.contains(id.getPath())) discover(player);
    }

    private static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        var output = event.getCrafting();
        var id = BuiltInRegistries.ITEM.getKey(output.getItem());
        if (!ArcaneArchives.ID.equals(id.getNamespace())) return;
        if (guide(output) || starter(id)) discover(player);
        if (!has(player, "discovery")) return;
        if (player.containerMenu instanceof GemCuttersTableMenu) {
            receipt(player, "cut/" + id.getPath(), "cutting", 8);
            GameplaySkillXp.repeated(player, SKILL, "cutting", 5, 90);
            ArchiveAdaptations.rewardCut(player, output, event.getInventory());
        } else if (starter(id)) {
            receipt(player, "built/" + id.getPath(), "fabrication", 10);
        }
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
        if (has(player, "discovery") || guide(player.getMainHandItem()) || guide(player.getOffhandItem())) {
            discover(player);
            return;
        }
        if (player.getInventory().items.stream().anyMatch(stack -> starter(BuiltInRegistries.ITEM.getKey(stack.getItem())))) {
            discover(player);
            return;
        }
        for (String key : ADVANCEMENTS) {
            var advancement = player.server.getAdvancements().getAdvancement(ArcaneArchives.id(key));
            if (advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone()) {
                discover(player);
                return;
            }
        }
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
            GameplaySkillXp.first(player, SKILL, "discovery", "archive_opened", 15);
        }
    }

    public static ServerPlayer owner(ArchiveDeviceBlockEntity device) {
        var owner = device.owner();
        return owner != null && device.getLevel() instanceof ServerLevel level
                ? level.getServer().getPlayerList().getPlayer(owner) : null;
    }

    public static void grewQuartz(ArchiveDeviceBlockEntity device) {
        var player = owner(device);
        if (GameplaySkillXp.eligible(player)) {
            receipt(player, "resonance", "resonance", 12);
            GameplaySkillXp.repeated(player, SKILL, "resonance", 5, 40);
        }
    }

    public static void bashed(Player actor) {
        if (actor instanceof ServerPlayer player) receipt(player, "bashing", "bashing", 8);
    }

    public static void converted(Player actor) {
        if (actor instanceof ServerPlayer player) receipt(player, "conversion", "fabrication", 12);
    }

    public static void catalogued(ServerPlayer player) {
        receipt(player, "manifest", "catalogue", 12);
    }

    public static void routed(Player actor) {
        if (actor instanceof ServerPlayer player && GameplaySkillXp.eligible(player)) {
            ArchiveAdaptations.afterRouting(player);
            receipt(player, "routed", "routing", 14);
        }
    }

    public static void transferred(Player actor) {
        if (actor instanceof ServerPlayer player && GameplaySkillXp.eligible(player)) {
            ArchiveAdaptations.afterTransfer(player);
            receipt(player, "amphora", "remote_fluid", 16);
            GameplaySkillXp.repeated(player, SKILL, "remote_fluid", 4, 40);
        }
    }

    public static void auditedStorage(Player actor, boolean tank) {
        if (actor instanceof ServerPlayer player) receipt(player, tank ? "full_tank" : "full_trove", "capacity", 18);
    }

    public static void spentCharge(Player actor, ItemStack gem) {
        if (actor instanceof ServerPlayer player) {
            var key = BuiltInRegistries.ITEM.getKey(gem.getItem());
            if (ArcaneArchives.ID.equals(key.getNamespace())) receipt(player, "gem/" + key.getPath(), "arsenal", 15);
        }
    }

    public static void recharged(Player actor) {
        if (actor instanceof ServerPlayer player) receipt(player, "recharged", "arsenal", 12);
    }

    public static void joinedHive(Player actor, UUID signer) {
        if (actor instanceof ServerPlayer player) {
            receipt(player, "hive", "hive", 16);
            var host = player.server.getPlayerList().getPlayer(signer);
            if (host != null) receipt(host, "hive", "hive", 16);
        }
    }

    private static void receipt(ServerPlayer player, String flag, String activity, int xp) {
        if (!GameplaySkillXp.eligible(player) || !remember(player, flag)) return;
        discover(player);
        GameplaySkillXp.first(player, SKILL, activity, flag, xp);
    }

    static boolean has(ServerPlayer player, String flag) {
        if (flag.equals("arsenal_enabled")) return ArchiveConfig.ARSENAL_ENABLED.get();
        if (flag.equals("hive") && ArchiveNetworks.get(player.server).hiveParticipants(player.getUUID()).size() > 1) return true;
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA).getBoolean(flag);
    }

    private static boolean remember(ServerPlayer player, String flag) {
        var root = player.getPersistentData();
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        var progress = persisted.getCompound(DATA);
        if (progress.getBoolean(flag)) return false;
        progress.putBoolean(flag, true);
        persisted.put(DATA, progress);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
        return true;
    }

    public static final class Enrollment {
        private boolean processed;
    }
}
