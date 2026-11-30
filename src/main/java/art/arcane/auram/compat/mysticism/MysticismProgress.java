package art.arcane.auram.compat.mysticism;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.blakebr0.mysticalagriculture.api.farmland.IEssenceFarmland;
import com.blakebr0.mysticalagriculture.block.MysticalCropBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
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
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Set;

public final class MysticismProgress {
    public static final String BASE_MOD = "mysticalagriculture";
    public static final String ADDON_MOD = "mysticalagradditions";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "mysticism");
    public static final ResourceLocation ICON = itemId("infusion_altar");
    private static final String HISTORY = "auram.mysticism";
    private static final String BOOK = "mysticalagriculture:guide";
    private static final ResourceLocation PATCHOULI_BOOK = ResourceLocation.fromNamespaceAndPath("patchouli", "guide_book");
    private static final Set<String> STARTERS = Set.of("inferium_seeds", "infusion_crystal", "master_infusion_crystal",
            "infusion_altar", "watering_can", "soulium_dagger", "harvester", "tinkering_table", "seed_reprocessor",
            "soul_extractor", "soulium_spawner", "awakening_altar", "enchanter", "experience_capsule");
    private static PlayerSection<Enrollment> enrollment;

    private MysticismProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Mysticism",
                "Grow essence crops, infuse new seeds, and awaken equipment through elemental work.", ICON, 0xB084DC);
        CarriedGuideOpened.listen(MysticismProgress::guide, MysticismProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(MysticismProgress::tick);
        bus.addListener(MysticismProgress::held);
        bus.addListener(MysticismProgress::crafted);
        bus.addListener(EventPriority.LOWEST, MysticismProgress::breakCrop);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("mysticism_enrollment", Enrollment.class, Enrollment::new);
        MysticismAdaptations.register(registrar);
    }

    public static ResourceLocation itemId(String path) {
        return path.indexOf(':') >= 0 ? ResourceLocation.tryParse(path) : ResourceLocation.tryBuild(BASE_MOD, path);
    }

    static boolean nativeItem(ResourceLocation id) {
        return id.getNamespace().equals(BASE_MOD) || id.getNamespace().equals(ADDON_MOD);
    }

    public static ResourceLocation itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    private static boolean guide(ItemStack stack) {
        return PATCHOULI_BOOK.equals(itemId(stack)) && stack.hasTag() && BOOK.equals(stack.getTag().getString("patchouli:book"));
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || !GameplaySkillXp.eligible(player) || enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        boolean previousWork = !state.checked && STARTERS.stream().map(MysticismProgress::item).anyMatch(item -> everCrafted(player, item));
        state.checked = true;
        if (has(player, "discovery") || previousWork || guide(player.getMainHandItem()) || guide(player.getOffhandItem())) {
            discover(player);
        }
    }

    private static void held(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot().getType() == EquipmentSlot.Type.HAND
                && guide(event.getTo())) discover(player);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getCrafting().isEmpty()) return;
        ResourceLocation id = itemId(event.getCrafting());
        if (guide(event.getCrafting())) {
            discover(player);
        } else if (nativeItem(id) && (STARTERS.contains(id.getPath()) || has(player, "discovery"))) {
            work(player, "made/" + id, 4, "crafting", 1, 20);
        }
    }

    private static void breakCrop(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer player)
                || !GameplaySkillXp.eligible(player)) return;
        var oldState = event.getState();
        if (!(oldState.getBlock() instanceof MysticalCropBlock plant) || !plant.isMaxAge(oldState)) return;
        var crop = plant.getCrop();
        var pos = event.getPos().immutable();
        var level = player.serverLevel();
        var ground = level.getBlockState(pos.below()).getBlock();
        boolean seedSoil = ground instanceof IEssenceFarmland && crop.getSecondaryChance(ground) > 0
                && crop.getTier().hasSecondarySeedDrop();
        var requiredCrux = crop.getCruxBlock();
        boolean onCrux = requiredCrux != null && level.getBlockState(pos.below(2)).is(requiredCrux);
        player.server.tell(new TickTask(player.server.getTickCount(), () -> {
            if (player.level() != level || !level.hasChunkAt(pos) || level.getBlockState(pos) == oldState) return;
            work(player, "harvest/" + crop.getName(), 7, "harvest", 1, 30);
            remember(player, "field/harvest");
            if (seedSoil) remember(player, "field/seed_soil");
            if (onCrux) remember(player, "field/crux");
        }));
    }

    public static void work(ServerPlayer player, String key, int first, String repeatGroup, int repeat, int limit) {
        if (!GameplaySkillXp.eligible(player)) return;
        discover(player);
        boolean known = has(player, key);
        remember(player, key);
        GameplaySkillXp.first(player, SKILL, key, key, first);
        if (known && repeat > 0) GameplaySkillXp.repeated(player, SKILL, repeatGroup, repeat, limit);
    }

    public static boolean has(ServerPlayer player, String key) {
        return player != null && player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(HISTORY).getBoolean(key);
    }

    static boolean qualifies(ServerPlayer player, String key) {
        if (!key.startsWith("gear/")) return has(player, key);
        var id = itemId(key.substring(5));
        var item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        return item != Items.AIR && (everCrafted(player, item) || has(player, "made/" + id)
                || player.getStats().getValue(Stats.ITEM_PICKED_UP.get(item)) > 0
                || player.getOffhandItem().is(item) || player.getInventory().items.stream().anyMatch(stack -> stack.is(item))
                || player.getInventory().armor.stream().anyMatch(stack -> stack.is(item)));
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
            GameplaySkillXp.first(player, SKILL, "discovery", "garden", 10);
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
        private transient boolean checked;
    }
}
