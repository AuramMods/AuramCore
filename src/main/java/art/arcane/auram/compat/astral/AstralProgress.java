package art.arcane.auram.compat.astral;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import hellfirepvp.astralsorcery.common.component.StoredLumenComponent;
import hellfirepvp.astralsorcery.common.event.RecipeEvent;
import hellfirepvp.astralsorcery.common.lib.BlocksAS;
import hellfirepvp.astralsorcery.common.lib.DataComponentsAS;
import hellfirepvp.astralsorcery.common.lib.ItemsAS;
import hellfirepvp.astralsorcery.common.research.PlayerProgress;
import hellfirepvp.astralsorcery.common.research.ResearchManager;
import hellfirepvp.astralsorcery.common.research.ResearchTier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.UUID;

public final class AstralProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "astrosorcerer");
    static final String ASTRA = "astralsorcery";
    private static final String MORPHED = "akashictome:is_morphing";
    private static final String TOME_DATA = "akashictome:data";
    private static final String DATA = "auram.astrosorcery";

    private static PlayerSection<Enrollment> enrollment;

    private AstralProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Astrosorcerer",
                "Practice Astrosorcery through starlight, constellations, attunement, and lumen.",
                id("tome"), 0x344C92);
        AstralGameplayXp.install();
        CarriedGuideOpened.listen(stack -> stack.is(ItemsAS.TOME.get()), AstralProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST, AstralProgress::onBreak);
        bus.addListener(AstralProgress::onPickup);
        bus.addListener(AstralProgress::onEquipmentChanged);
        bus.addListener(AstralProgress::onLogin);
        bus.addListener(AstralProgress::onPlayerTick);
        bus.addListener(AstralProgress::onAltar);
        bus.addListener(AstralProgress::onInfusion);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("astrosorcery_enrollment", Enrollment.class, Enrollment::new);
        AstralAdaptations.register(registrar);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ASTRA, path);
    }

    static PlayerProgress research(ServerPlayer player) {
        return ResearchManager.getProgress(player, LogicalSide.SERVER);
    }

    static boolean hasTier(ServerPlayer player, ResearchTier tier) {
        return research(player).getTierReached().isThisLaterOrEqual(tier);
    }

    public static boolean hasReachedResonance(ServerPlayer player) {
        return hasTier(player, ResearchTier.RESONANCE);
    }

    public static boolean hasAttuned(ServerPlayer player) {
        return research(player).wasOnceAttuned();
    }

    static boolean advancement(ServerPlayer player, ResourceLocation id) {
        var advancement = player.server.getAdvancements().getAdvancement(id);
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    static boolean eligible(ServerPlayer player) {
        return player != null && !(player instanceof FakePlayer) && !player.isSpectator();
    }

    static boolean discovered(ServerPlayer player) {
        if (!eligible(player)) return false;
        if (flag(player, "discovered")) return true;
        var progress = research(player);
        if (progress.getTierReached().isThisLater(ResearchTier.SHIMMER)
                || progress.hasLearnedToNavigateTome() || progress.wasOnceAttuned()
                || !progress.getKnownConstellations().isEmpty() || !progress.getSeenConstellations().isEmpty()
                || !progress.getSeenFocalPoints().isEmpty()
                || hasDiscoveryItem(player)) {
            mark(player, "discovered");
            return true;
        }
        return false;
    }

    private static boolean hasDiscoveryItem(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (discoveryItem(inventory.getItem(slot))) return true;
        }
        return false;
    }

    private static boolean discoveryItem(ItemStack stack) {
        return stack.is(ItemsAS.AQUAMARINE.get()) || isMorphedAstralTome(stack);
    }

    private static boolean isMorphedAstralTome(ItemStack stack) {
        var tag = stack.getTag();
        return stack.is(ItemsAS.TOME.get()) && tag != null && tag.getBoolean(MORPHED)
                && tag.contains(TOME_DATA, Tag.TAG_COMPOUND);
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            if (event.getState().is(BlocksAS.AQUAMARINE_SHALE.get())) discover(player);
            AstralGameplayXp.mined(player, event.getState());
        }
    }

    private static void onPickup(PlayerEvent.ItemPickupEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && discoveryItem(event.getStack())) discover(player);
    }

    private static void onEquipmentChanged(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isMorphedAstralTome(event.getTo())) discover(player);
    }

    static boolean foundBinding(ServerPlayer player) {
        if (flag(player, "bound_lumen")) return true;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!DataComponentsAS.STORED_LUMEN.getOrDefault(stack, StoredLumenComponent.EMPTY).boundLumen().isEmpty()) {
                mark(player, "bound_lumen");
                return true;
            }
        }
        return false;
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && discovered(player)) enroll(player);
    }

    public static void discover(ServerPlayer player) {
        if (!eligible(player)) return;
        mark(player, "discovered");
        enroll(player);
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || !eligible(player)) return;
        if (player.tickCount % 40 == 0) {
            var profile = AuramAdapt.profile(player);
            if (profile != null && enrollment != null && !profile.section(enrollment).processed && discovered(player)) {
                enroll(player);
            }
        }
        if (player.isShiftKeyDown() && player.tickCount % 20 == 0) AstralAdaptations.inspect(player);
    }

    static void reconcileEnrollment(ServerPlayer player) {
        if (discovered(player)) enroll(player);
    }

    private static void enroll(ServerPlayer player) {
        var profile = AuramAdapt.profile(player);
        if (profile == null || enrollment == null) return;
        var state = profile.section(enrollment);
        if (state.processed) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            state.processed = true;
            profile.requestSave();
        }
    }

    private static void onAltar(RecipeEvent.Altar.End event) {
        var player = online(event.getActiveRecipe().getPlayerUUID());
        var recipe = event.getRecipe().id();
        if (!eligible(player) || event.getRecipe().value().getOutputs().isEmpty()) return;
        AstralGameplayXp.altar(player, event.getRecipe().value());
        if (!ASTRA.equals(recipe.getNamespace())) return;
        markRecipe(player, recipe);
        if (recipe.getPath().startsWith("altar/iridescent_crystal_")) mark(player, "iridescent_tool");
        if (recipe.getPath().startsWith("altar/") && recipe.getPath().endsWith("_artifact_enhance")) {
            mark(player, "artifact_enhanced");
        }
    }

    private static void onInfusion(RecipeEvent.Infusion.End event) {
        var player = online(event.getActiveRecipe().getPlayerId());
        if (eligible(player) && !event.getRecipe().value().getOutput().isEmpty()) {
            mark(player, "infused");
            markRecipe(player, event.getRecipe().id());
            AstralGameplayXp.infusion(player);
        }
    }

    private static void markRecipe(ServerPlayer player, ResourceLocation recipe) {
        if (ASTRA.equals(recipe.getNamespace())) mark(player, "recipe/" + recipe.getPath());
    }

    private static ServerPlayer online(UUID owner) {
        var server = ServerLifecycleHooks.getCurrentServer();
        return owner == null || server == null ? null : server.getPlayerList().getPlayer(owner);
    }

    static boolean flag(ServerPlayer player, String key) {
        return data(player).getBoolean(key);
    }

    static void mark(ServerPlayer player, String key) {
        CompoundTag data = data(player);
        if (data.getBoolean(key)) return;
        data.putBoolean(key, true);
        save(player, data);
    }

    static CompoundTag data(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA);
    }

    static void save(ServerPlayer player, CompoundTag data) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(DATA, data);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    public static final class Enrollment {
        private boolean processed;
    }
}
