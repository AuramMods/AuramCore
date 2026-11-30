package art.arcane.auram.compat.occultism;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.klikli_dev.occultism.common.advancement.RitualTrigger;
import com.klikli_dev.occultism.common.blockentity.DimensionalMineshaftBlockEntity;
import com.klikli_dev.occultism.common.container.storage.StableWormholeContainer;
import com.klikli_dev.occultism.common.container.storage.StorageControllerContainer;
import com.klikli_dev.occultism.common.container.storage.StorageRemoteContainer;
import com.klikli_dev.occultism.common.ritual.Ritual;
import com.klikli_dev.occultism.crafting.recipe.RitualRecipe;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Set;
import java.util.function.Consumer;

public final class OccultProgress {
    public static final String MOD = "occultism";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "occult");
    public static final ResourceLocation ICON = id("dictionary_of_spirits");
    private static final String DATA = "auram.occult";
    private static final String MINER_OWNER = DATA + ".mineshaft_owner";
    private static final Set<String> WORKSHOP = Set.of("golden_sacrificial_bowl", "sacrificial_bowl",
            "brush", "divination_rod", "storage_controller", "book_of_calling", "chalk_white", "chalk_gold",
            "chalk_red", "chalk_purple", "iesnium_pickaxe", "iesnium_axe", "iesnium_shovel",
            "magic_lamp_empty", "spirit_attuned_gem");
    private static final Set<String> HARVEST = Set.of("datura", "otherworld_log", "otherworld_log_natural",
            "silver_ore", "silver_ore_deepslate", "iesnium_ore", "iesnium_ore_natural");
    private static PlayerSection<Enrollment> enrollment;

    private OccultProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Occult", "Open the Otherworld, work pentacles, and bind spirits to useful tasks.", ICON, 0xAE89D2);
        CarriedGuideOpened.listen(stack -> ICON.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())),
                OccultProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(OccultProgress::crafted);
        bus.addListener(OccultProgress::tick);
        bus.addListener(OccultProgress::storageOpened);
        bus.addListener(EventPriority.LOWEST, OccultProgress::placedMineshaft);
        bus.addListener(EventPriority.LOWEST, OccultProgress::harvested);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("occult_enrollment", Enrollment.class, Enrollment::new);
        OccultAdaptations.register(registrar);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.tryParse(path.contains(":") ? path : MOD + ":" + path);
    }

    public static boolean eligible(Player actor) {
        return actor instanceof ServerPlayer player && GameplaySkillXp.eligible(player);
    }

    public static boolean has(ServerPlayer player, String proof) {
        return state(player).getBoolean(proof);
    }

    public static boolean qualifies(ServerPlayer player, String proof) {
        if (proof.startsWith("native/")) return completedAdvancement(player, proof.substring(7));
        if (!proof.startsWith("gear/")) return has(player, proof);
        ResourceLocation key = id(proof.substring(5));
        if (key == null) return false;
        var item = BuiltInRegistries.ITEM.get(key);
        return item != Items.AIR && (player.getOffhandItem().is(item)
                || player.getInventory().items.stream().anyMatch(stack -> stack.is(item))
                || player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0);
    }

    private static boolean completedAdvancement(ServerPlayer player, String name) {
        var key = id("occultism/" + name);
        var advancement = key == null ? null : player.server.getAdvancements().getAdvancement(key);
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static boolean completedRitualCriterion(ServerPlayer player, Advancement advancement) {
        var progress = player.getAdvancements().getOrStartProgress(advancement);
        return advancement.getCriteria().entrySet().stream().anyMatch(entry -> {
            if (!(entry.getValue().getTrigger() instanceof RitualTrigger.Instance)) return false;
            var criterion = progress.getCriterion(entry.getKey());
            return criterion != null && criterion.isDone();
        });
    }

    private static void discover(ServerPlayer player) {
        if (!has(player, "discovery")) save(player, data -> data.putBoolean("discovery", true));
        var profile = enrollment == null ? null : AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (state.enrolled) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            state.enrolled = true;
            GameplaySkillXp.first(player, SKILL, "discovery", "dictionary", 10);
            profile.requestSave();
        }
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !eligible(event.player) || event.player.tickCount % 20 != 0 || enrollment == null)
            return;
        ServerPlayer player = (ServerPlayer) event.player;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (!state.checked) {
            state.checked = true;
            var dictionary = BuiltInRegistries.ITEM.get(ICON);
            if (player.getStats().getValue(Stats.ITEM_CRAFTED.get(dictionary)) > 0)
                work(player, "make/dictionary", 7, "craft", 0, 0);
            for (Advancement adv : player.server.getAdvancements().getAllAdvancements()) {
                var key = adv.getId();
                if (!MOD.equals(key.getNamespace()) || !key.getPath().startsWith("occultism/")) continue;
                String path = key.getPath().substring("occultism/".length());
                if (player.server.getRecipeManager().byKey(id("ritual/" + path)).orElse(null) instanceof RitualRecipe
                        && completedRitualCriterion(player, adv)) recordRitual(player, path, false);
            }
        }
        if (has(player, "discovery") || ICON.equals(BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()))
                || ICON.equals(BuiltInRegistries.ITEM.getKey(player.getOffhandItem().getItem()))) discover(player);
    }

    private static void work(ServerPlayer player, String proof, int first, String activity, int repeat, int cap) {
        discover(player);
        boolean known = has(player, proof);
        if (!known) save(player, data -> data.putBoolean(proof, true));
        GameplaySkillXp.first(player, SKILL, proof, proof, first);
        if (known && repeat > 0) GameplaySkillXp.repeated(player, SKILL, activity, repeat, cap);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !eligible(player)) return;
        var result = BuiltInRegistries.ITEM.getKey(event.getCrafting().getItem());
        if (!MOD.equals(result.getNamespace())) return;
        String key = result.getPath();
        if (result.equals(ICON)) work(player, "make/dictionary", 7, "craft", 0, 0);
        else if (key.startsWith("book_of_binding_bound_")) work(player, "binding/" + key.substring(22), 9, "binding", 1, 12);
        else if (WORKSHOP.contains(key)) work(player, "make/" + key, 7, "craft", 1, 12);
    }

    private static void harvested(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !eligible(player)
                || !player.hasCorrectToolForDrops(event.getState())) return;
        var block = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock());
        if (!MOD.equals(block.getNamespace()) || !HARVEST.contains(block.getPath())) return;
        if (event.getState().getBlock() instanceof CropBlock crop && !crop.isMaxAge(event.getState())) return;
        work(player, "gather/" + block.getPath(), 5, "gathering", 1, 10);
    }

    public static void ritual(ServerPlayer player, Ritual ritual) {
        if (!eligible(player)) return;
        var key = ritual.getRecipe().getId();
        if (!MOD.equals(key.getNamespace()) || !key.getPath().startsWith("ritual/")) return;
        recordRitual(player, key.getPath().substring(7), true);
    }

    private static void recordRitual(ServerPlayer player, String path, boolean repeat) {
        work(player, "ritual/complete", 8, "rites", 0, 0);
        work(player, "ritual/" + path, 12, "rites", repeat ? 2 : 0, 20);
    }

    public static boolean mark(ServerPlayer player) {
        int rate = OccultAdaptations.benefit(player, OccultAdaptations.Perk.CHALK);
        work(player, "chalk/mark", 7, "chalk", 1, 10);
        return accrue(player, "wear/chalk", rate);
    }

    public static void fire(ServerPlayer player, ItemStack result) {
        if (!eligible(player) || result.isEmpty()) return;
        int ordinary = OccultAdaptations.benefit(player, OccultAdaptations.Perk.EMBER);
        work(player, "fire/convert", 8, "fire", 1, 12);
        var key = BuiltInRegistries.ITEM.getKey(result.getItem());
        if (MOD.equals(key.getNamespace())) work(player, "fire/" + key.getPath(), 5, "fire", 0, 0);
        long clock = player.server.overworld().getGameTime();
        var progress = state(player);
        if (ordinary > 0 && (!progress.contains("ember_tick") || clock - progress.getLong("ember_tick") >= 20)) {
            ExperienceOrb.award(player.serverLevel(), player.position(), ordinary);
            save(player, data -> data.putLong("ember_tick", clock));
        }
    }

    public static void healed(ServerPlayer player) {
        if (eligible(player)) work(player, "spirit/heal", 8, "healing", 1, 10);
    }

    public static void crushed(ServerPlayer player) {
        if (eligible(player)) work(player, "crusher/work", 10, "crushing", 1, 16);
    }

    private static void storageOpened(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !eligible(player)) return;
        var menu = event.getContainer();
        if (menu instanceof StorageControllerContainer controller && controller.getStorageController() != null)
            work(player, "storage/controller", 10, "storage", 0, 0);
        else if (menu instanceof StorageRemoteContainer remote && remote.getStorageController() != null)
            work(player, "storage/remote", 12, "storage", 0, 0);
        else if (menu instanceof StableWormholeContainer wormhole && wormhole.getStorageController() != null)
            work(player, "storage/wormhole", 12, "storage", 0, 0);
    }

    private static void placedMineshaft(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel world)
                || !(world.getBlockEntity(event.getPos()) instanceof DimensionalMineshaftBlockEntity machine)) return;
        if (event.getEntity() instanceof ServerPlayer player && eligible(player))
            machine.getPersistentData().putUUID(MINER_OWNER, player.getUUID());
        else machine.getPersistentData().remove(MINER_OWNER);
        machine.setChanged();
    }

    public static ServerPlayer minerOwner(DimensionalMineshaftBlockEntity machine) {
        if (!(machine.getLevel() instanceof ServerLevel world) || !machine.getPersistentData().hasUUID(MINER_OWNER))
            return null;
        var player = world.getServer().getPlayerList().getPlayer(machine.getPersistentData().getUUID(MINER_OWNER));
        return player != null && player.serverLevel() == world && eligible(player) ? player : null;
    }

    public static boolean mined(ServerPlayer player, ItemStack lamp) {
        int rate = OccultAdaptations.benefit(player, OccultAdaptations.Perk.LAMP);
        work(player, "miner/output", 12, "mining", 1, 16);
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(lamp.getItem());
        if (MOD.equals(key.getNamespace()) && key.getPath().startsWith("miner_"))
            work(player, "miner/" + key.getPath().substring(6), 8, "mining", 0, 0);
        return accrue(player, "wear/lamp", rate);
    }

    private static boolean accrue(ServerPlayer player, String key, int rate) {
        if (rate <= 0) return false;
        int balance = state(player).getInt(key) + rate;
        save(player, data -> data.putInt(key, balance % 100));
        return balance >= 100;
    }

    private static CompoundTag state(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA);
    }

    private static void save(ServerPlayer player, Consumer<CompoundTag> edit) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag data = persisted.getCompound(DATA);
        edit.accept(data);
        persisted.put(DATA, data);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static final class Enrollment {
        private boolean enrolled;
        private transient boolean checked;
    }
}
