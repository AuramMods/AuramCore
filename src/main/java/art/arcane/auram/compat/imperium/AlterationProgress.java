package art.arcane.auram.compat.imperium;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;

import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.ToIntBiFunction;

public final class AlterationProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "alteration");
    public static final ResourceLocation ICON = ResourceLocation.fromNamespaceAndPath("imperium", "wand");
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation BOOK_ITEM = ResourceLocation.fromNamespaceAndPath("patchouli", "guide_book");
    private static final String BOOK_ID = "imperium:imperium";
    private static final String DATA = "auram.alteration";
    private static final Set<String> HARDWARE = Set.of("wand", "roh_core", "matter_pylon", "roh_energy_tap",
            "roh_mana_tap", "connection_wand", "spline_wand", "echo_wand", "plan", "pod");
    private static final Set<String> SHAPES = Set.of("cyl", "hcyl", "sphere", "hsphere", "ellipse", "hellipse",
            "pyramid", "hpyramid", "wall", "overlay");
    private static final Set<String> FIELD_WORK = Set.of("till", "sow", "reap", "replant");
    private static PlayerSection<Enrollment> enrollment;

    private AlterationProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Alteration",
                "Link a Roh network, lay out a worksite, and bring paid alterations from plan to world.",
                ICON, 0x77C2FA);
        CarriedGuideOpened.listen(AlterationProgress::guide, AlterationProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(AlterationProgress::heldBook);
        bus.addListener(AlterationProgress::onCraft);
        bus.addListener(AlterationProgress::onLogin);
        bus.addListener(AlterationProgress::onTick);
        connectNativeWork();
    }

    private static void connectNativeWork() {
        try {
            var api = Class.forName("art.arcane.imperium.edit.RohProgress");
            var connect = api.getMethod("connect", BiConsumer.class, ToIntBiFunction.class);
            BiConsumer<ServerPlayer, Map.Entry<String, Integer>> receipts = (player, receipt) ->
                    complete(player, receipt.getKey(), receipt.getValue());
            ToIntBiFunction<ServerPlayer, String> benefit = AlterationAdaptations::benefit;
            connect.invoke(null, receipts, benefit);
        } catch (ClassNotFoundException olderImperium) {
            LOGGER.info("Imperium does not expose Alteration work receipts in this version");
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Could not register the Imperium Alteration integration", failure);
        }
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("alteration_enrollment", Enrollment.class, Enrollment::new);
        AlterationAdaptations.register(registrar);
    }

    private static boolean guide(ItemStack item) {
        return BOOK_ITEM.equals(BuiltInRegistries.ITEM.getKey(item.getItem())) && item.getTag() != null
                && BOOK_ID.equals(item.getTag().getString("patchouli:book"));
    }

    private static boolean hardware(ItemStack item) {
        var id = BuiltInRegistries.ITEM.getKey(item.getItem());
        return id.getNamespace().equals("imperium") && HARDWARE.contains(id.getPath());
    }

    private static void heldBook(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot().getType() == EquipmentSlot.Type.HAND
                && !has(player, "discovery") && guide(event.getTo())) discover(player);
    }

    private static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        var stack = event.getCrafting();
        if (guide(stack) || hardware(stack)) discover(player);
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (has(player, "discovery") && id.getNamespace().equals("imperium")
                && !id.getPath().equals("plan") && !id.getPath().equals("pod")) {
            receipt(player, "crafted/" + id.getPath(), "fabrication", 10);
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
        if (has(player, "discovery") || guide(player.getMainHandItem()) || guide(player.getOffhandItem())
                || hardware(player.getOffhandItem()) || player.getInventory().items.stream().anyMatch(AlterationProgress::hardware)) {
            discover(player);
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
            GameplaySkillXp.first(player, SKILL, "discovery", "commissioned", 15);
        }
    }

    private static void complete(ServerPlayer player, String action, int amount) {
        if (!GameplaySkillXp.eligible(player) || amount <= 0) return;
        discover(player);
        if (action.startsWith("edit/")) {
            String command = action.substring("edit/".length());
            AlterationAdaptations.afterEdit(player, FIELD_WORK.contains(command), command.equals("connect") || command.equals("line"));
            remember(player, "first_edit");
            receipt(player, action, "work_order", 10);
            if (SHAPES.contains(command)) receipt(player, "shape", "geometry", 10);
            if (FIELD_WORK.contains(command)) receipt(player, "farm", "farming", 10);
            if (command.equals("connect") || command.equals("line")) receipt(player, "route", "routing", 10);
            if (!command.equals("undo")) {
                GameplaySkillXp.repeated(player, SKILL, "altered_blocks", 2 + Math.min(16, (int) Math.sqrt(amount)), 140);
            }
        } else if (action.startsWith("pod/")) {
            receipt(player, action, "pods", 16);
            if (action.equals("pod/deployed")) {
                GameplaySkillXp.repeated(player, SKILL, "deployments", 3 + Math.min(12, (int) Math.sqrt(amount)), 70);
            }
        }
    }

    private static void receipt(ServerPlayer player, String key, String channel, int xp) {
        if (remember(player, key)) GameplaySkillXp.first(player, SKILL, channel, key, xp);
    }

    static boolean has(ServerPlayer player, String key) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA).getBoolean(key);
    }

    private static boolean remember(ServerPlayer player, String key) {
        if (has(player, key)) return false;
        var root = player.getPersistentData();
        var saved = root.getCompound(Player.PERSISTED_NBT_TAG);
        var work = saved.getCompound(DATA);
        work.putBoolean(key, true);
        saved.put(DATA, work);
        root.put(Player.PERSISTED_NBT_TAG, saved);
        return true;
    }

    public static final class Enrollment {
        private boolean processed;
    }
}
