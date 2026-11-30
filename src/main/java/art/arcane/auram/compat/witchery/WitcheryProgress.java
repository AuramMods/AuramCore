package art.arcane.auram.compat.witchery;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.witchery.item.GuideBookItem;
import art.arcane.witchery.capability.WitcheryPlayerDataProvider;
import art.arcane.witchery.entity.CovenWitch;
import art.arcane.witchery.infusion.InfusionEnergy;
import art.arcane.witchery.infusion.SpellKnowledge;
import art.arcane.witchery.item.TaglockItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.CropBlock;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class WitcheryProgress {
    public static final String MOD = "witchery";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", MOD);
    public static final ResourceLocation ICON = id("book_herbology");
    private static final String DATA = "auramWitchery";
    private static final String DISCOVERY = "discovery";
    private static final String OPERATOR = "auramWitcheryOperator";
    private static final Set<String> STARTERS = Set.of("witchesovenidle", "anointing_paste", "distilleryidle",
            "kettle", "spinningwheel");
    private static final Set<String> STARTER_BLOCKS = Set.of("witchesovenidle", "cauldron", "distilleryidle", "kettle",
            "spinningwheel");
    private static final Set<String> CRAFTED = Set.of("altar", "boline", "arthana", "attuned_stone", "taglockkit",
            "poppetshelf", "death_protection_poppet", "grassper", "crittersnare", "dreamweave_of_nightmares",
            "brazier", "broom", "daylightcollector", "vampirebook", "coffinblock", "silvervat", "silversword",
            "wolfaltar", "bloodcrucible");
    private static final Set<String> GROWN_CROPS = Set.of("mandrake", "belladonna", "snowbell", "artichoke",
            "wolfsbane", "garlicplant", "wormwood");
    private static final Set<String> DIMENSIONS = Set.of("dream", "mirror", "torment");
    private static final Map<String, Integer> BOSSES = Map.of("hornedhuntsman", 24, "lordoftorment", 26, "death", 32,
            "leonard", 30, "goblinmog", 20, "goblingulg", 20, "reflection", 18);
    private static final Set<String> FIELD_MOBS = Set.of("spirit", "nightmare", "demon", "hellhound", "ent", "witchhunter");
    private static final Set<String> RITES = Set.of("rite_of_charging", "rite_of_the_barrier", "rite_of_the_barrier_portable",
            "rite_of_natures_power", "rite_of_cooking", "rite_of_climate_change", "rite_of_binding_a_waystone",
            "rite_of_binding_a_waystone_portable", "rite_of_binding_a_creature_waystone", "rite_of_traveling_to_a_waystone",
            "rite_of_the_seer_stone", "rite_of_the_crystal_ball", "rite_of_the_mystic_branch", "rite_of_infusing_the_broom",
            "rite_of_infusing_soaring", "rite_of_infusing_grave", "rite_of_summoning_a_reflection", "rite_of_the_mirror",
            "rite_of_binding_a_familiar", "rite_of_witch_summoning", "rite_of_infusion_recharging", "rite_of_necromantic_stone",
            "rite_of_necromancy_spectral_stone", "rite_of_necromancy_bind_spectral_stone", "rite_of_binding_scarecrow",
            "rite_of_binding_trent", "rite_of_binding_witchsladder", "rite_of_imp_summoning", "curse_of_the_wolf",
            "cure_lycanthropy", "curse_of_misfortune", "cure_of_misfortune",
            "infusion_of_the_light", "infusion_of_the_overworld", "infusion_of_otherwhere", "infusion_of_the_infernal");
    private static PlayerSection<Enrollment> enrollment;

    private WitcheryProgress() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD, path);
    }

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Witchery",
                "Tend the witchwood groves, brew their reagents, and master the circles, spirits, and curses of Witchery.",
                ICON, 0xBC82D3);
        CarriedGuideOpened.listen(stack -> stack.getItem() instanceof GuideBookItem, WitcheryProgress::readGuide);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(WitcheryProgress::tick);
        bus.addListener(WitcheryProgress::crafted);
        bus.addListener(WitcheryProgress::changedDimension);
        bus.addListener(EventPriority.LOWEST, WitcheryProgress::placed);
        bus.addListener(EventPriority.LOWEST, WitcheryProgress::harvested);
        bus.addListener(EventPriority.LOWEST, WitcheryProgress::defeated);
        bus.addListener(EventPriority.LOWEST, WitcheryProgress::mounted);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("witchery_enrollment", Enrollment.class, Enrollment::new);
        WitcheryAdaptations.register(registrar);
    }

    public static boolean has(ServerPlayer player, String proof) {
        return state(player).getBoolean(proof);
    }

    public static boolean qualifies(ServerPlayer player, String proof) {
        if (has(player, proof)) return true;
        if (proof.startsWith("gear/")) {
            Item gear = item(proof.substring(5));
            return gear != Items.AIR && (hasCrafted(player, gear) || player.getOffhandItem().is(gear)
                    || player.getInventory().items.stream().anyMatch(stack -> stack.is(gear)));
        }
        if (proof.equals("field/self_poppet")) {
            return player.getInventory().items.stream()
                    .anyMatch(stack -> stack.is(item("death_protection_poppet")) && TaglockItem.isBoundTo(stack, player))
                    || player.getOffhandItem().is(item("death_protection_poppet"))
                    && TaglockItem.isBoundTo(player.getOffhandItem(), player);
        }
        return false;
    }

    public static void discover(ServerPlayer player) {
        record(player, DISCOVERY, Activity.DISCOVERY.first);
    }

    public static void readGuide(ServerPlayer player) {
        work(player, "field/guide_read", Activity.DISCOVERY);
    }

    public static void finishedRite(ServerPlayer caster, ResourceLocation recipe) {
        if (!MOD.equals(recipe.getNamespace()) || recipe.getPath().equals("remove_vampirism")) return;
        if (RITES.contains(recipe.getPath())) work(caster, "rite/" + recipe.getPath(), Activity.MILESTONE);
        work(caster, "field/circle", Activity.RITE);
    }

    public static int vampireRank(ServerPlayer player) {
        return WitcheryPlayerDataProvider.get(player).map(data -> data.getVampireLevel()).orElse(0);
    }

    public static void curedVampire(ServerPlayer caster) {
        record(caster, "rite/remove_vampirism", 13);
    }

    public static void anointedCauldron(ServerPlayer player) {
        work(player, "place/cauldron", Activity.DISCOVERY);
    }

    public static void tamedPet(ServerPlayer player) {
        work(player, "field/tamed_pet", Activity.FIELD);
    }

    public static void collected(ServerPlayer player, String station, ItemStack output) {
        ResourceLocation result = BuiltInRegistries.ITEM.getKey(output.getItem());
        if (station.equals("oven") && !result.getNamespace().equals(MOD)) return;
        work(player, "workshop/" + station, Activity.WORKSHOP);
        if (result.getNamespace().equals(MOD)) {
            record(player, station + "/" + result.getPath(), 6);
        }
    }

    public static void bottledKettle(ServerPlayer player, ResourceLocation recipe) {
        work(player, "workshop/kettle", Activity.BREW);
        if (recipe != null && recipe.getNamespace().equals(MOD) && recipe.getPath().startsWith("kettle/")) {
            record(player, recipe.getPath(), 6);
        }
    }

    public static void bottledCauldron(ServerPlayer player, CompoundTag recipe) {
        if (recipe == null) return;
        if (recipe.contains("FixedRitual")) {
            var fixed = ResourceLocation.tryParse(recipe.getString("FixedRitual"));
            if (fixed != null) finishedCauldron(player, fixed);
        } else {
            work(player, "workshop/custom_brew", Activity.BREW);
        }
    }

    public static void finishedCauldron(ServerPlayer player, ResourceLocation recipe) {
        if (!recipe.getNamespace().equals(MOD)) return;
        work(player, "workshop/fixed_cauldron", Activity.BREW);
        record(player, "cauldron/" + recipe.getPath(), 8);
    }

    public static void cut(ServerPlayer player) {
        work(player, "field/boline_cut", Activity.HARVEST);
    }

    public static void sprigged(ServerPlayer player, BlockState result) {
        work(player, "field/sprig", Activity.FIELD);
        if (result.is(BuiltInRegistries.BLOCK.get(id("wormwood")))) {
            record(player, "field/wormwood_mutation", 8);
        }
    }

    public static void readAltar(ServerPlayer player) {
        work(player, "field/formed_altar", Activity.FIELD);
    }

    public static void readPrediction(ServerPlayer player) {
        work(player, "field/prediction", Activity.POWER);
    }

    public static void boundTaglock(ServerPlayer player, boolean self) {
        work(player, self ? "field/self_taglock" : "field/taglock", Activity.FIELD);
    }

    public static void setOperator(BlockEntity station, ServerPlayer actor) {
        if (GameplaySkillXp.eligible(actor)) {
            station.getPersistentData().putUUID(OPERATOR, actor.getUUID());
        } else if (station.getPersistentData().contains(OPERATOR)) {
            station.getPersistentData().remove(OPERATOR);
        } else {
            return;
        }
        station.setChanged();
    }

    public static ServerPlayer operator(BlockEntity station) {
        if (station == null || !(station.getLevel() instanceof ServerLevel level)
                || !station.getPersistentData().hasUUID(OPERATOR)) return null;
        var actor = level.getServer().getPlayerList().getPlayer(station.getPersistentData().getUUID(OPERATOR));
        return GameplaySkillXp.eligible(actor) && actor.serverLevel() == level ? actor : null;
    }

    public static void finishedBrazier(BlockEntity station, String recipe) {
        var player = operator(station);
        work(player, "workshop/brazier", Activity.WORKSHOP);
        record(player, "brazier/" + recipe.toLowerCase(Locale.ROOT), 8);
    }

    public static void mutated(ServerPlayer player, BlockState result) {
        work(player, "field/mutation", Activity.FIELD);
        if (result.is(BuiltInRegistries.BLOCK.get(id("witchsapling")))) {
            record(player, "field/witchwood", 8);
        }
    }

    public static void spentInfusion(ServerPlayer player) {
        work(player, "field/infusion_cast", Activity.POWER);
    }

    public static void shifted(ServerPlayer player) {
        work(player, "field/moon_charm", Activity.POWER);
    }

    public static void usedVampirePower(ServerPlayer player) {
        work(player, "field/vampire_power", Activity.POWER);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var path = BuiltInRegistries.ITEM.getKey(event.getCrafting().getItem());
        if (!MOD.equals(path.getNamespace())) return;
        if (STARTERS.contains(path.getPath()) || CRAFTED.contains(path.getPath()) && has(player, DISCOVERY)) {
            work(player, "craft/" + path.getPath(), Activity.CRAFT);
        }
        if (event.getCrafting().is(item("death_protection_poppet")) && TaglockItem.isBoundTo(event.getCrafting(), player)) {
            work(player, "field/self_poppet", Activity.FIELD);
        }
    }

    private static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var path = BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock());
        if (MOD.equals(path.getNamespace()) && STARTER_BLOCKS.contains(path.getPath())) {
            work(player, "place/" + path.getPath(), Activity.DISCOVERY);
        }
    }

    private static void harvested(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !has(player, DISCOVERY)) return;
        var path = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock());
        if (!MOD.equals(path.getNamespace()) || !GROWN_CROPS.contains(path.getPath())) return;
        var state = event.getState();
        if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
            work(player, "harvest/" + path.getPath(), Activity.HARVEST);
        }
    }

    private static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var to = event.getTo().location();
        if (MOD.equals(to.getNamespace()) && DIMENSIONS.contains(to.getPath())) {
            work(player, "visit/" + to.getPath(), Activity.VISIT);
        }
    }

    private static void defeated(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        var key = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        if (!MOD.equals(key.getNamespace())) return;
        var amount = BOSSES.get(key.getPath());
        if (amount != null) {
            record(player, "defeat/" + key.getPath(), amount);
        } else if (FIELD_MOBS.contains(key.getPath())) {
            work(player, "defeat/" + key.getPath(), Activity.COMBAT);
        }
    }

    private static void mounted(EntityMountEvent event) {
        if (event.isMounting() && event.getEntityMounting() instanceof ServerPlayer player
                && BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntityBeingMounted().getType()).equals(id("broom"))) {
            work(player, "field/broom_ride", Activity.FIELD);
        }
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || !GameplaySkillXp.eligible(player)) return;
        var profile = enrollment == null ? null : AuramAdapt.profile(player);
        if (profile != null) {
            var entry = profile.section(enrollment);
            if (!entry.checked) {
                entry.checked = true;
                profile.requestSave();
                if (!has(player, DISCOVERY) && STARTERS.stream().anyMatch(path -> hasCrafted(player, item(path)))) {
                    work(player, "field/historical_workshop", Activity.DISCOVERY);
                }
            }
        }
        reconcileNative(player);
        if (has(player, DISCOVERY) && enroll(player)) payPending(player);
    }

    private static void reconcileNative(ServerPlayer player) {
        var nativeData = WitcheryPlayerDataProvider.get(player).resolve().orElse(null);
        if (nativeData != null) {
            ranks(player, "vampire", nativeData.getVampireLevel());
            ranks(player, "wolf", nativeData.getWerewolfLevel());
            if (nativeData.getVampireLevelCap() >= 4) record(player, "field/vampire_book", 9);
        }
        int infusion = InfusionEnergy.type(player);
        if (infusion > 0 && infusion <= 4) record(player, "infusion/" + infusion, 12);
        if (SpellKnowledge.TORMENTUM.isKnown(player)) record(player, "spell/tormentum", 12);
        int coven = CovenWitch.covenSize(player);
        if (coven > 0) record(player, "field/coven", 9);
        if (coven >= 6) record(player, "field/full_coven", 12);
    }

    private static void ranks(ServerPlayer player, String line, int nativeRank) {
        if (nativeRank <= 0) return;
        var data = state(player);
        String key = "highest/" + line;
        int recorded = data.getInt(key);
        for (int rank = recorded + 1; rank <= nativeRank; rank++) {
            record(player, line + "/" + rank, 10);
        }
        if (nativeRank > recorded) state(player).putInt(key, nativeRank);
    }

    private static Item item(String path) {
        var key = ResourceLocation.tryParse(MOD + ":" + path);
        return key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
    }

    private static boolean hasCrafted(ServerPlayer player, Item item) {
        return item != Items.AIR && player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0;
    }

    private static boolean enroll(ServerPlayer player) {
        var profile = enrollment == null ? null : AuramAdapt.profile(player);
        if (profile == null) return false;
        var entry = profile.section(enrollment);
        if (entry.assigned) return true;
        var outcome = AuramSkills.assign(player, SKILL);
        if (outcome != AuramSkills.Change.CHANGED && outcome != AuramSkills.Change.UNCHANGED) return false;
        entry.assigned = true;
        profile.requestSave();
        return true;
    }

    private static void work(ServerPlayer player, String proof, Activity activity) {
        if (!GameplaySkillXp.eligible(player)) return;
        if (record(player, proof, activity.first) || activity.limit == 0) return;
        String key = activity.name().toLowerCase(Locale.ROOT);
        var data = state(player);
        long now = player.server.overworld().getGameTime();
        long previous = data.getLong("tick/" + key);
        if (now >= previous && now - previous < 20) return;
        data.putLong("tick/" + key, now);
        GameplaySkillXp.repeated(player, SKILL, key, 1, activity.limit);
    }

    private static boolean record(ServerPlayer player, String proof, int amount) {
        if (!GameplaySkillXp.eligible(player) || has(player, proof)) return false;
        var persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        var data = persisted.getCompound(DATA);
        data.putBoolean(DISCOVERY, true);
        data.putBoolean(proof, true);
        persisted.put(DATA, data);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        if (enroll(player)) {
            GameplaySkillXp.first(player, SKILL, proof, proof, amount);
        } else {
            var pending = data.getCompound("pending");
            pending.putInt(proof, amount);
            data.put("pending", pending);
        }
        return true;
    }

    private static void payPending(ServerPlayer player) {
        var data = state(player);
        if (!data.contains("pending")) return;
        var pending = data.getCompound("pending");
        for (String proof : pending.getAllKeys()) {
            GameplaySkillXp.first(player, SKILL, proof, proof, pending.getInt(proof));
        }
        data.remove("pending");
    }

    private static CompoundTag state(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA);
    }

    private enum Activity {
        DISCOVERY(8, 0), CRAFT(10, 0), FIELD(8, 18), HARVEST(7, 20),
        RITE(13, 24), MILESTONE(8, 0), VISIT(12, 0), WORKSHOP(10, 25), BREW(11, 25), POWER(9, 20), COMBAT(11, 25);

        private final int first;
        private final int limit;

        Activity(int first, int limit) {
            this.first = first;
            this.limit = limit;
        }
    }

    public static final class Enrollment {
        private boolean checked;
        private boolean assigned;
    }
}
