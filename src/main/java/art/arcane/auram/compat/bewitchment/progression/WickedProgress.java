package art.arcane.auram.compat.bewitchment.progression;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.mixin.bewitchment.progression.BewitchmentWorkAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class WickedProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "wicked");
    public static final ResourceLocation ICON = nativeId("book_of_shadows");
    private static final String RECEIPTS = "auram.wicked";
    private static final String CAST = "auram.wicked.cast";
    private static final Set<String> STARTERS = Set.of("book_of_shadows", "athame", "witch_cauldron");
    private static final Set<String> EQUIPMENT = Set.of(
            "caduceus", "scepter", "harbinger", "horned_spear", "zephyr_harness",
            "cypress_broom", "elder_broom", "juniper_broom", "dragons_blood_broom", "crystal_ball", "brazier");
    private static final Set<String> OILS = Set.of(
            "aqua_cerate", "cleansing_balm", "earth_ichor", "fiery_serum", "grim_elixir", "heaven_extract");
    private static final Set<String> WILDLIFE = Set.of("hellhound", "werewolf", "vampire", "ghost");
    private static final Set<String> FORMIDABLE = Set.of("demon", "baphomet", "leonard", "herne", "lilith");
    private static final Set<String> HISTORIC_UNLOCKS = Set.of("athame", "witch_cauldron", "caduceus",
            "scepter", "harbinger", "horned_spear", "demon_heart", "demon_horn", "chalk");
    private static final Map<String, Integer> RITES = Map.ofEntries(
            Map.entry("summon_demon", 25), Map.entry("summon_baphomet", 29), Map.entry("summon_leonard", 29),
            Map.entry("summon_wither", 25), Map.entry("teleport_entities", 20),
            Map.entry("grow", 17), Map.entry("push_mobs", 18), Map.entry("enchant", 23),
            Map.entry("cleanse", 22), Map.entry("bind_familiar", 22));
    private static final Set<UUID> WAITING_FOR_PROFILE = new HashSet<>();
    private static PlayerSection<Enrollment> enrollment;

    private WickedProgress() {}

    public static ResourceLocation nativeId(String path) {
        return ResourceLocation.fromNamespaceAndPath("bewitchment", path);
    }

    public static String path(ResourceLocation id) {
        return "bewitchment".equals(id.getNamespace()) ? id.getPath() : "";
    }

    public static String itemPath(ItemStack stack) {
        return path(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static String entityPath(net.minecraft.world.entity.Entity entity) {
        return path(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Wicked",
                "Tend a living altar, bottle useful brews, draw circles, bind familiars and bargain with strange powers.",
                ICON, 0xB687D0);
        CarriedGuideOpened.listen(stack -> ICON.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())),
                WickedProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(WickedProgress::login);
        bus.addListener(WickedProgress::logout);
        bus.addListener(WickedProgress::tick);
        bus.addListener(WickedProgress::held);
        bus.addListener(WickedProgress::crafted);
        bus.addListener(EventPriority.LOWEST, WickedProgress::kill);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("wicked_enrollment", Enrollment.class, Enrollment::new);
        WickedAdaptations.register(registrar);
    }

    private static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WAITING_FOR_PROFILE.add(player.getUUID());
    }

    private static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WAITING_FOR_PROFILE.remove(player.getUUID());
    }

    private static void restore(ServerPlayer player) {
        WickedPendingWork.get(player.server).restore(player);
        reconcile(player, true);
        var nativeFamiliar = BewitchmentWorkAccess.auram$familiar(player);
        if (nativeFamiliar != null) {
            work(player, "familiar/bound", 25, 0, 0);
            work(player, "familiar/" + BuiltInRegistries.ENTITY_TYPE.getKey(nativeFamiliar).getPath(), 12, 0, 0);
        }
        for (String name : Set.of("baphomet", "leonard", "herne", "lilith")) {
            String pledge = "pledge.bewitchment." + name;
            if (BewitchmentWorkAccess.auram$pledged(player, pledge)) pledged(player, pledge);
        }
        transformationAcquired(player);
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0 || enrollment == null || !GameplaySkillXp.eligible(player)) return;
        if (WAITING_FOR_PROFILE.contains(player.getUUID()) && AuramAdapt.profile(player) != null) {
            WAITING_FOR_PROFILE.remove(player.getUUID());
            restore(player);
        }
        if (!has(player, "discovery") || WAITING_FOR_PROFILE.contains(player.getUUID())) reconcile(player, false);
        if (!isBroomPassenger(player)) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        var vehicle = player.getVehicle();
        var current = vehicle.position();
        var previous = state.lastRidePosition;
        if (vehicle.getUUID().equals(state.lastBroom) && state.lastRideTick == player.tickCount - 20
                && previous != null && current.distanceToSqr(previous) >= 1 && current.distanceToSqr(previous) < 256) {
            if (++state.rideSamples >= 3) {
                work(player, "flight/ride", 18, 2, 28);
                work(player, "flight/" + entityPath(vehicle), 8, 0, 0);
                state.rideSamples = 0;
            }
        } else {
            state.rideSamples = 0;
        }
        state.lastRideTick = player.tickCount;
        state.lastBroom = vehicle.getUUID();
        state.lastRidePosition = current;
    }

    private static boolean isBroomPassenger(ServerPlayer player) {
        var vehicle = player.getVehicle();
        return vehicle != null && vehicle.getFirstPassenger() == player && entityPath(vehicle).endsWith("_broom");
    }

    private static void reconcile(ServerPlayer player, boolean full) {
        if (enrollment == null || !GameplaySkillXp.eligible(player)) return;
        if (has(player, "discovery")) {
            discover(player);
            return;
        }
        if (STARTERS.contains(itemPath(player.getMainHandItem())) || STARTERS.contains(itemPath(player.getOffhandItem()))
                || player.getInventory().items.stream().map(WickedProgress::itemPath)
                        .anyMatch(path -> !path.equals("book_of_shadows") && STARTERS.contains(path))) {
            discover(player);
            return;
        }
        if (!full) return;
        boolean hasEquipment = player.getInventory().items.stream().anyMatch(stack -> EQUIPMENT.contains(itemPath(stack)));
        boolean priorUnlock = HISTORIC_UNLOCKS.stream().map(name ->
                player.server.getAdvancements().getAdvancement(nativeId("hidden_unlocks/" + name)))
                .anyMatch(advancement -> advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone());
        if (hasEquipment || priorUnlock || STARTERS.stream().anyMatch(path -> everCrafted(player, path))) discover(player);
    }

    private static boolean everCrafted(ServerPlayer player, String path) {
        var item = BuiltInRegistries.ITEM.get(nativeId(path));
        return item != Items.AIR && player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0;
    }

    private static void held(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot().getType() == EquipmentSlot.Type.HAND
                && STARTERS.contains(itemPath(event.getTo()))) discover(player);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        String path = itemPath(event.getCrafting());
        if (STARTERS.contains(path)) discover(player);
        if (!path.isEmpty() && has(player, "discovery")) work(player, "made/" + path, 6, 0, 0);
    }

    private static void kill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        String kind = entityPath(event.getEntity());
        if (FORMIDABLE.contains(kind)) {
            work(player, "hunt/" + kind, "demon".equals(kind) ? 22 : 32, 0, 0);
        } else if (WILDLIFE.contains(kind)) {
            work(player, "hunt/" + kind, 16, 1, 20);
        }
    }

    public static void pledged(LivingEntity user, String pledge) {
        if (pledge.startsWith("pledge.bewitchment.")) {
            work(user, "demon/pledge", 22, 0, 0);
            work(user, "pledge/" + pledge.substring("pledge.bewitchment.".length()), 16, 0, 0);
        }
    }

    public static void transformationAcquired(Player user) {
        if (!(user instanceof ServerPlayer player) || !isWorker(player)) return;
        if (BewitchmentWorkAccess.auram$vampire(player, true)) work(player, "moon/vampire", 22, 0, 0);
        if (BewitchmentWorkAccess.auram$werewolf(player, true)) work(player, "moon/werewolf", 22, 0, 0);
    }

    public static void transformed(Player user) {
        if (!(user instanceof ServerPlayer player) || !isWorker(player)) return;
        if (BewitchmentWorkAccess.auram$vampire(player, false)) work(player, "moon/bat", 14, 0, 0);
        if (BewitchmentWorkAccess.auram$werewolf(player, false)) work(player, "moon/wolf", 14, 0, 0);
    }

    public static void bottled(Player player, ItemStack result) {
        String path = itemPath(result);
        if (OILS.contains(path)) {
            work(player, "oil/" + path, 11, 0, 0);
            work(player, "oil/bottled", 12, 1, 30);
        } else if (isBrew(result)) {
            work(player, "brew/bottled", 16, 2, 30);
            if (net.minecraft.world.item.alchemy.PotionUtils.getCustomEffects(result).size() > 1) {
                work(player, "brew/compound", 18, 0, 0);
            }
        }
    }

    public static boolean isBrew(ItemStack stack) {
        return stack.is(Items.POTION) && stack.hasTag() && stack.getTag().getBoolean("BewitchmentBrew")
                && !net.minecraft.world.item.alchemy.PotionUtils.getCustomEffects(stack).isEmpty();
    }

    public static void rememberCast(BlockEntity tile, LivingEntity caster, String kind) {
        if (!(tile.getLevel() instanceof ServerLevel)) return;
        var data = tile.getPersistentData();
        data.remove(CAST);
        if (caster instanceof ServerPlayer player && isWorker(player)) {
            var cast = new CompoundTag();
            cast.putUUID("Player", player.getUUID());
            cast.putString("Kind", kind);
            data.put(CAST, cast);
        }
        tile.setChanged();
    }

    private static UUID takeCast(BlockEntity tile, String kind) {
        var data = tile.getPersistentData();
        var cast = data.getCompound(CAST);
        data.remove(CAST);
        tile.setChanged();
        return kind.equals(cast.getString("Kind")) && cast.hasUUID("Player") ? cast.getUUID("Player") : null;
    }

    private static void paidCast(ServerLevel level, UUID owner, String proof, int first, int repeat, int limit) {
        if (owner == null) return;
        var player = level.getServer().getPlayerList().getPlayer(owner);
        if (GameplaySkillXp.eligible(player) && AuramAdapt.profile(player) != null) {
            work(player, proof, first, repeat, limit);
        } else {
            WickedPendingWork.get(level.getServer()).awardOnReturn(owner, proof, first);
        }
    }

    public static void ritual(BlockEntity tile, String function) {
        if (!(tile.getLevel() instanceof ServerLevel level)) return;
        UUID caster = takeCast(tile, "glyph/" + function);
        paidCast(level, caster, "circle/" + function, RITES.getOrDefault(function, 16), 0, 0);
        paidCast(level, caster, "circle/paid", 16, 2, 36);
    }

    public static void curse(BlockEntity tile) {
        if (tile.getLevel() instanceof ServerLevel level) {
            paidCast(level, takeCast(tile, "curse"), "signs/curse", 19, 2, 26);
        }
    }

    static boolean isWorker(ServerPlayer player) {
        // Bewitchment's dispenser uses a detached ServerPlayer rather than Forge's FakePlayer.
        return GameplaySkillXp.eligible(player) && player.server.getPlayerList().getPlayer(player.getUUID()) == player;
    }

    public static void work(LivingEntity actor, String key, int first, int repeat, int limit) {
        if (!(actor instanceof ServerPlayer player) || !isWorker(player) || enrollment == null) return;
        discover(player);
        remember(player, key);
        GameplaySkillXp.first(player, SKILL, "milestone", key, first);
        if (repeat > 0) GameplaySkillXp.repeated(player, SKILL, key, repeat, limit);
    }

    static boolean qualifies(ServerPlayer player, String key) {
        if (!key.startsWith("gear/")) return has(player, key);
        String path = key.substring(5);
        ResourceLocation id = ResourceLocation.tryBuild("bewitchment", path);
        if (id == null) return false;
        var item = BuiltInRegistries.ITEM.get(id);
        return item != Items.AIR && (everCrafted(player, path) || has(player, "made/" + path)
                || player.getOffhandItem().is(item) || player.getInventory().items.stream().anyMatch(stack -> stack.is(item))
                || player.getInventory().armor.stream().anyMatch(stack -> stack.is(item)));
    }

    public static void discover(ServerPlayer player) {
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
            GameplaySkillXp.first(player, SKILL, "discovery", "hedge", 13);
            profile.requestSave();
        }
    }

    public static boolean has(ServerPlayer player, String key) {
        return player != null && player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(RECEIPTS).getBoolean(key);
    }

    private static void remember(ServerPlayer player, String key) {
        CompoundTag root = player.getPersistentData();
        CompoundTag persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag progress = persisted.getCompound(RECEIPTS);
        if (progress.getBoolean(key)) return;
        progress.putBoolean(key, true);
        persisted.put(RECEIPTS, progress);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static final class Enrollment {
        private boolean enrolled;
        private transient Vec3 lastRidePosition;
        private transient UUID lastBroom;
        private transient int lastRideTick;
        private transient int rideSamples;
    }
}
