package art.arcane.auram.compat.theurgy;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class TheurgyProgress {
    public static final String MOD = "theurgy";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", MOD);
    public static final ResourceLocation ICON = id("the_hermetica_icon");
    private static final ResourceLocation GUIDE_ITEM = ResourceLocation.fromNamespaceAndPath("modonomicon", "modonomicon");
    private static final String BOOK_NBT = "modonomicon:book_id";
    private static final String DATA = "auramTheurgy";
    private static final String OWNER = "auramTheurgyOwner";
    private static final String DISCOVERY = "discovery";
    private static final List<String> STARTERS = List.of("divination_rod_t1", "divination_rod_t2", "liquefaction_cauldron");
    private static final List<String> ADVANCEMENTS = List.of("has_basic_rod", "has_t2_rod", "has_liquefaction_cauldron");
    private static final Set<String> RODS = Set.of("divination_rod_t1", "divination_rod_t2", "divination_rod_t3",
            "divination_rod_t4", "amethyst_divination_rod", "sulfur_attuned_divination_rod_abundant",
            "sulfur_attuned_divination_rod_common", "sulfur_attuned_divination_rod_rare",
            "sulfur_attuned_divination_rod_precious");
    private static final Set<String> APPARATUS = Set.of("sal_ammoniac_accumulator", "pyromantic_brazier",
            "calcination_oven", "distiller", "liquefaction_cauldron", "incubator", "mercury_catalyst",
            "caloric_flux_emitter", "sulfuric_flux_emitter", "fermentation_vat", "digestion_vat");
    private static final Set<String> NITER = Set.of("metals_common", "gems_common", "mobs_abundant", "other_minerals_abundant");
    private static final Set<String> RECIPES = Set.of(
            // This selector stays bounded to the Journal's specific recipe milestones.
            "accumulation/sal_ammoniac_from_water",
            "accumulation/sal_ammoniac_from_water_and_sal_ammoniac_crystal",
            "calcination/mineral_from_other_minerals",
            "calcination/mineral_from_strata_salt",
            "calcination/strata_from_cobblestone",
            "digestion/alchemical_sulfur_gems_precious_from_rare",
            "digestion/alchemical_sulfur_metals_common_from_rare",
            "digestion/alchemical_sulfur_metals_precious_from_rare",
            "digestion/alchemical_sulfur_metals_rare_from_common",
            "digestion/alchemical_sulfur_other_minerals_common_from_abundant",
            "digestion/purified_gold",
            "distillation/cobblestone",
            "incubation/gems_diamond_from_alchemical_sulfur_diamond",
            "incubation/gems_quartz_from_alchemical_sulfur_quartz",
            "incubation/ingots_gold_from_alchemical_sulfur_gold",
            "incubation/ingots_iron_from_alchemical_sulfur_iron",
            "incubation/ingots_netherite_from_alchemical_sulfur_netherite",
            "liquefaction/alchemical_sulfur_bone_from_bone",
            "liquefaction/alchemical_sulfur_coal_from_charcoal",
            "liquefaction/alchemical_sulfur_iron_from_raw_materials_iron",
            "liquefaction/alchemical_sulfur_lapis_from_gems_lapis",
            "liquefaction/alchemical_sulfur_quartz_from_gems_quartz",
            "reformation/alchemical_sulfur_bone_from_alchemical_sulfur_mobs_abundant",
            "reformation/alchemical_sulfur_diamond_from_alchemical_sulfur_gems_precious",
            "reformation/alchemical_sulfur_gems_rare_from_alchemical_sulfur_metals_rare",
            "reformation/alchemical_sulfur_gold_from_alchemical_sulfur_metals_rare",
            "reformation/alchemical_sulfur_iron_from_alchemical_sulfur_metals_common",
            "reformation/alchemical_sulfur_metals_common_from_alchemical_sulfur_gems_common",
            "reformation/alchemical_sulfur_metals_common_from_alchemical_sulfur_other_minerals_common",
            "reformation/alchemical_sulfur_netherite_from_alchemical_sulfur_metals_precious",
            "reformation/alchemical_sulfur_quartz_from_alchemical_sulfurs_gems_common"
    );
    private static PlayerSection<Enrollment> enrollment;

    private TheurgyProgress() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD, path);
    }

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Theurgy",
                "Divine materials, separate their three principles, and reform them with Mercury Flux.", ICON, 0xECA869);
        CarriedGuideOpened.listen(TheurgyProgress::isGuide, TheurgyProgress::readGuide);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(TheurgyProgress::tick);
        bus.addListener(TheurgyProgress::crafted);
        bus.addListener(EventPriority.LOWEST, TheurgyProgress::placed);
        bus.addListener(EventPriority.LOWEST, TheurgyProgress::broken);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("theurgy_enrollment", Enrollment.class, Enrollment::new);
        TheurgyAdaptations.register(registrar);
    }

    public static boolean isGuide(ItemStack stack) {
        return GUIDE_ITEM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                && stack.hasTag() && "theurgy:the_hermetica".equals(stack.getTag().getString(BOOK_NBT));
    }

    public static boolean has(ServerPlayer player, String proof) {
        return state(player).getBoolean(proof);
    }

    public static boolean qualifies(ServerPlayer player, String proof) {
        if (!proof.startsWith("gear/")) return has(player, proof);
        var key = ResourceLocation.tryParse(MOD + ":" + proof.substring(5));
        var item = key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
        return item != Items.AIR && (player.getOffhandItem().is(item)
                || player.getInventory().items.stream().anyMatch(stack -> stack.is(item))
                || player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0);
    }

    private static void readGuide(ServerPlayer player) {
        work(player, "field/book_held", Activity.DISCOVERY);
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || !GameplaySkillXp.eligible(player) || enrollment == null) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var entry = profile.section(enrollment);
        if (!entry.checked) {
            entry.checked = true;
            profile.requestSave();
            if (!has(player, DISCOVERY) && historical(player)) work(player, "field/historical", Activity.DISCOVERY);
        }
        if ((isGuide(player.getMainHandItem()) || isGuide(player.getOffhandItem())) && !has(player, "field/book_held")) {
            readGuide(player);
        }
        if (has(player, DISCOVERY)) enroll(player);
        var data = state(player);
        if (data.contains("pending")) {
            var pending = data.getCompound("pending");
            for (String proof : pending.getAllKeys()) awardFirst(player, proof, pending.getInt(proof));
            data.remove("pending");
        }
    }

    private static boolean historical(ServerPlayer player) {
        for (String item : STARTERS) {
            if (player.getStats().getValue(Stats.ITEM_CRAFTED.get(BuiltInRegistries.ITEM.get(id(item)))) > 0) return true;
        }
        for (String path : ADVANCEMENTS) {
            var advancement = player.server.getAdvancements().getAdvancement(id(path));
            if (advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone()) return true;
        }
        return false;
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var stack = event.getCrafting();
        if (isGuide(stack)) {
            work(player, "field/book_crafted", Activity.DISCOVERY);
            return;
        }
        var item = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (MOD.equals(item.getNamespace()) && (RODS.contains(item.getPath()) || APPARATUS.contains(item.getPath()))) {
            work(player, "craft/" + item.getPath(), Activity.CRAFT);
        }
    }

    private static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        var block = BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock());
        if (!MOD.equals(block.getNamespace()) || !APPARATUS.contains(block.getPath())) return;
        var tile = event.getLevel().getBlockEntity(event.getPos());
        if (tile == null) return;
        tile.getPersistentData().putUUID(OWNER, player.getUUID());
        tile.setChanged();
        if (block.getPath().equals("liquefaction_cauldron")) work(player, "field/cauldron_placed", Activity.DISCOVERY);
    }

    private static void broken(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !has(player, DISCOVERY)
                || !player.hasCorrectToolForDrops(event.getState())) return;
        var key = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock());
        if (MOD.equals(key.getNamespace()) && (key.getPath().equals("sal_ammoniac_ore")
                || key.getPath().equals("deepslate_sal_ammoniac_ore"))) work(player, "mine/sal_ammoniac", Activity.ORE);
    }

    public static ServerPlayer operator(BlockEntity tile) {
        if (tile == null || !(tile.getLevel() instanceof ServerLevel level)) return null;
        var data = tile.getPersistentData();
        if (!data.hasUUID(OWNER)) return null;
        var player = level.getServer().getPlayerList().getPlayer(data.getUUID(OWNER));
        return GameplaySkillXp.eligible(player) && player.level() == level && player.isAlive() ? player : null;
    }

    public static void attuned(Player actor) {
        if (actor instanceof ServerPlayer player) work(player, "rod/attune", Activity.TUNE);
    }

    public static void scanned(ServerPlayer player, ItemStack stack) {
        if (!GameplaySkillXp.eligible(player)) return;
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        var proof = switch (key.getPath()) {
            case "amethyst_divination_rod" -> "rod/amethyst";
            case "divination_rod_t4" -> "rod/netherite";
            default -> key.getPath().startsWith("sulfur_attuned_divination_rod_") ? "rod/sulfur" : "rod/scan";
        };
        work(player, proof, Activity.SCAN);
        mark(player, "rod/scan");
    }

    public static void heated(BlockEntity tile, String source) {
        work(operator(tile), "heat/" + source, source.equals("brazier") ? Activity.BRAZIER : Activity.CALORIC);
    }

    public static void converted(BlockEntity tile) {
        work(operator(tile), "energy/catalyst", Activity.CATALYST);
    }

    public static void completed(BlockEntity tile, ResourceLocation recipe) {
        var player = operator(tile);
        if (player == null) return;
        var type = BuiltInRegistries.BLOCK.getKey(tile.getBlockState().getBlock()).getPath();
        var activity = switch (type) {
            case "sal_ammoniac_accumulator" -> Activity.ACCUMULATION;
            case "calcination_oven" -> Activity.CALCINATION;
            case "distiller" -> Activity.DISTILLATION;
            case "liquefaction_cauldron" -> Activity.LIQUEFACTION;
            case "incubator" -> Activity.INCUBATION;
            case "fermentation_vat" -> Activity.FERMENTATION;
            case "digestion_vat" -> Activity.DIGESTION;
            case "sulfuric_flux_emitter" -> Activity.REFORMATION;
            default -> null;
        };
        if (activity == null) return;
        work(player, "apparatus/" + type, activity);
        if (!MOD.equals(recipe.getNamespace())) return;
        var path = recipe.getPath();
        if (RECIPES.contains(path)) work(player, "batch/" + path, Activity.RECIPE);
        if (activity == Activity.FERMENTATION && path.startsWith("fermentation/alchemical_sulfur_")) {
            int starter = path.indexOf("_using_");
            if (starter < 0) return;
            var family = path.substring("fermentation/alchemical_sulfur_".length(), starter);
            if (NITER.contains(family)) work(player, "niter/" + family, Activity.RECIPE);
        }
    }

    private static void enroll(ServerPlayer player) {
        var profile = enrollment == null ? null : AuramAdapt.profile(player);
        if (profile == null) return;
        var entry = profile.section(enrollment);
        if (entry.assigned) return;
        var change = AuramSkills.assign(player, SKILL);
        if (change == AuramSkills.Change.CHANGED || change == AuramSkills.Change.UNCHANGED) {
            entry.assigned = true;
            profile.requestSave();
        }
    }

    private static void work(ServerPlayer player, String proof, Activity activity) {
        if (!GameplaySkillXp.eligible(player)) return;
        var data = state(player);
        if (!data.getBoolean(proof)) {
            mark(player, DISCOVERY);
            mark(player, proof);
            enroll(player);
            if (AuramAdapt.profile(player) != null) {
                awardFirst(player, proof, activity.first);
            } else {
                var pending = state(player).getCompound("pending");
                pending.putInt(proof, activity.first);
                state(player).put("pending", pending);
            }
        } else if (activity.cap > 0) {
            var now = player.level().getGameTime();
            var tickKey = "tick/" + activity.name();
            if (now - data.getLong(tickKey) >= 20 || now < data.getLong(tickKey)) {
                data.putLong(tickKey, now);
                GameplaySkillXp.repeated(player, SKILL, activity.name().toLowerCase(Locale.ROOT), 1, activity.cap);
            }
        }
    }

    private static void awardFirst(ServerPlayer player, String proof, int amount) {
        GameplaySkillXp.first(player, SKILL, proof, proof, amount);
    }

    private static void mark(ServerPlayer player, String proof) {
        var root = player.getPersistentData();
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        var data = persisted.getCompound(DATA);
        data.putBoolean(proof, true);
        persisted.put(DATA, data);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static CompoundTag state(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA);
    }

    private enum Activity {
        DISCOVERY(8, 0), CRAFT(10, 0), ORE(8, 24), TUNE(8, 18), SCAN(9, 24), BRAZIER(9, 18), CALORIC(12, 18),
        ACCUMULATION(10, 25), CALCINATION(10, 25), DISTILLATION(11, 25), LIQUEFACTION(12, 25), INCUBATION(14, 25),
        CATALYST(12, 20), FERMENTATION(12, 25), DIGESTION(14, 25), REFORMATION(16, 25), RECIPE(6, 0);

        private final int first;
        private final int cap;

        Activity(int first, int cap) {
            this.first = first;
            this.cap = cap;
        }
    }

    public static final class Enrollment {
        private boolean checked;
        private boolean assigned;
    }
}
