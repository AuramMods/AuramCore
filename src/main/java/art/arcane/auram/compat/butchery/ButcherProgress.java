package art.arcane.auram.compat.butchery;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class ButcherProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "butcher");
    public static final ResourceLocation ICON = itemId("iron_cleaver");
    private static final String HISTORY = "auram.butcher";
    private static final String BOOK = "butchery:butchers_guide";
    private static final ResourceLocation GUIDE_ITEM = ResourceLocation.fromNamespaceAndPath("patchouli", "guide_book");
    private static final Set<String> STARTERS = Set.of("bone_cleaver", "copper_cleaver", "iron_cleaver",
            "gold_cleaver", "diamond_cleaver", "netherite_cleaver", "blood_grate", "skin_rack",
            "meat_grinder", "oak_butchers_table", "metal_butchers_table");
    private static final Set<UUID> LOGGING_IN = new HashSet<>();
    private static PlayerSection<Enrollment> enrollment;
    private static boolean installed;

    private ButcherProgress() {}

    public static ResourceLocation itemId(String path) {
        return path.indexOf(':') >= 0 ? ResourceLocation.tryParse(path) : ResourceLocation.tryBuild("butchery", path);
    }

    public static String itemPath(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals("butchery") ? id.getPath() : "";
    }

    public static boolean installed() {
        return installed;
    }

    public static void install() {
        installed = true;
        AuramSkills.register(SKILL.getPath(), "Butcher",
                "Process mob drops, cure hides, prepare food, and make workshop trophies.", ICON, 0xCB8C69);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(ButcherProgress::login);
        bus.addListener(ButcherProgress::logout);
        bus.addListener(ButcherProgress::tick);
        bus.addListener(ButcherProgress::held);
        bus.addListener(ButcherProgress::crafted);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("butcher_enrollment", Enrollment.class, Enrollment::new);
        ButcherAdaptations.register(registrar);
    }

    private static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) LOGGING_IN.add(player.getUUID());
    }

    private static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) LOGGING_IN.remove(player.getUUID());
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || !GameplaySkillXp.eligible(player)
                || AuramAdapt.profile(player) == null) return;
        boolean login = LOGGING_IN.remove(player.getUUID());
        if (has(player, "discovery") || guide(player.getMainHandItem()) || guide(player.getOffhandItem())
                || login && (advancement(player, "butcher") || STARTERS.stream()
                .map(ButcherProgress::item).anyMatch(item -> everCrafted(player, item)))) {
            discover(player);
        }
    }

    private static void held(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot().getType() == EquipmentSlot.Type.HAND
                && guide(event.getTo())) discover(player);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        String path = itemPath(event.getCrafting());
        if (STARTERS.contains(path) || path.endsWith("_butchers_table")) discover(player);
        if (!path.isEmpty() && has(player, "discovery")) work(player, "made/" + path, 4, 0, 0);
    }

    private static boolean guide(ItemStack stack) {
        return GUIDE_ITEM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                && stack.hasTag() && BOOK.equals(stack.getTag().getString("patchouli:book"));
    }

    public static void work(ServerPlayer player, String key, int first, int repeat, int limit) {
        if (!GameplaySkillXp.eligible(player)) return;
        discover(player);
        boolean known = has(player, key);
        if (!known) remember(player, key);
        GameplaySkillXp.first(player, SKILL, key, key, first);
        if (known && repeat > 0) GameplaySkillXp.repeated(player, SKILL, key, repeat, limit);
    }

    public static boolean has(ServerPlayer player, String key) {
        return player != null && player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(HISTORY).getBoolean(key);
    }

    static boolean qualifies(ServerPlayer player, String key) {
        if (key.startsWith("adv/")) return advancement(player, key.substring(4));
        if (!key.startsWith("gear/")) return has(player, key);
        String path = key.substring(5);
        Item item = item(path);
        return item != Items.AIR && (everCrafted(player, item) || has(player, "made/" + path)
                || player.getStats().getValue(Stats.ITEM_PICKED_UP.get(item)) > 0
                || player.getOffhandItem().is(item) || player.getInventory().items.stream().anyMatch(stack -> stack.is(item))
                || player.getInventory().armor.stream().anyMatch(stack -> stack.is(item)));
    }

    private static boolean advancement(ServerPlayer player, String path) {
        var id = ResourceLocation.tryBuild("butchery", path);
        var advancement = id == null ? null : player.server.getAdvancements().getAdvancement(id);
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static Item item(String path) {
        var id = itemId(path);
        return id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
    }

    private static boolean everCrafted(ServerPlayer player, Item item) {
        return item != Items.AIR && player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0;
    }

    private static void discover(ServerPlayer player) {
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
            GameplaySkillXp.first(player, SKILL, "discovery", "workshop", 10);
            profile.requestSave();
        }
    }

    private static void remember(ServerPlayer player, String key) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag progress = persisted.getCompound(HISTORY);
        if (progress.getBoolean(key)) return;
        progress.putBoolean(key, true);
        persisted.put(HISTORY, progress);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static final class Enrollment {
        private boolean enrolled;
    }
}
