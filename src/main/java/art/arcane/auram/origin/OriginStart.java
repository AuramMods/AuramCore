package art.arcane.auram.origin;

import art.arcane.auram.Auram;
import art.arcane.auram.books.BookLibraryNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class OriginStart {
    public static final int HOLD_MILLIS = 1500;
    private static final ResourceLocation LIFE_MENDING = ResourceLocation.fromNamespaceAndPath("apotheosis", "life_mending");
    static final int SPAWN_RADIUS = 1;
    private static final int SPAWN_TIMEOUT_TICKS = 1200;
    private static final int TERRAIN_SEARCH_TIMEOUT_TICKS = 2400;
    private static final long HOLD_NANOS = TimeUnit.MILLISECONDS.toNanos(HOLD_MILLIS);
    private static final long HOLD_EXPIRY_NANOS = TimeUnit.SECONDS.toNanos(30);
    static final String RETURN = "Return";
    private static final String WAITING = "Waiting";
    private static final TicketType<UUID> SPAWN_TICKET =
            TicketType.create("auram_origin_spawn", Comparator.<UUID>naturalOrder());
    private static final Set<MinecraftServer> NEW_LOCAL_WORLDS = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<ServerPlayer, Hold> HOLDS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Departure> DEPARTURES = new WeakHashMap<>();
    private static final Set<ServerPlayer> LEAVING = Collections.newSetFromMap(new WeakHashMap<>());

    private record Hold(ResourceLocation id, long startedAt) {}
    private static final class Reveal {
        private boolean seen;
    }
    interface SpawnSearch {
        BlockPos nextCandidate(ServerLevel level);
        boolean exhausted();
        BlockPos landing(ServerLevel level, BlockPos candidate);

        default int chunkRadius() {
            return SPAWN_RADIUS;
        }
    }

    private record Departure(OriginDefinition origin, ServerLevel level, BlockPos spawn, ChunkPos chunk,
                             int chunkRadius, int deadline, SpawnSearch search, Reveal reveal, boolean prepared) {
        Departure at(BlockPos candidate) {
            return new Departure(origin, level, candidate, candidate == null ? null : new ChunkPos(candidate),
                    search.chunkRadius(), deadline, search, reveal, prepared);
        }
    }

    private OriginStart() {}

    @SubscribeEvent
    public static void recordNewLocalWorld(ServerAboutToStartEvent event) {
        MinecraftServer server = event.getServer();
        var worldData = server.getWorldData();
        if (!server.isDedicatedServer() && !worldData.overworldData().isInitialized()
                && worldData.getLoadedPlayerTag() == null) {
            NEW_LOCAL_WORLDS.add(server);
        }
    }

    public static void prepareLogin(ServerPlayer player, CompoundTag saved) {
        boolean newLocalOwner = isLocalOwner(player) && NEW_LOCAL_WORLDS.remove(player.server);
        if ((!newLocalOwner && saved != null && !saved.isEmpty()) || OriginApi.currentOrigin(player).isPresent()) return;
        CompoundTag profile = OriginApi.profile(player);
        profile.putBoolean(WAITING, true);
        OriginApi.save(player, profile);
    }

    static boolean isLocalOwner(ServerPlayer player) {
        return !player.server.isDedicatedServer() && player.server.isSingleplayerOwner(player.getGameProfile());
    }

    public static ResourceKey<Level> loginDestination(ServerPlayer player, Connection connection, ResourceKey<Level> saved) {
        if ((OriginReset.pending(player) || OriginApi.currentOrigin(player).isEmpty() && waitingForSelection(OriginApi.profile(player)))
                && (isLocalOwner(player) || OriginNetwork.available(connection))
                && player.server.getLevel(ZeroDimension.key()) != null) {
            return ZeroDimension.key();
        }
        return saved;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (OriginReset.pending(player)) {
            OriginReset.resume(player);
            return;
        }
        if (ZeroDimension.contains(player.level())) {
            if (OriginApi.currentOrigin(player).isPresent()) recover(player);
            else keepInZero(player);
        } else if (loginDestination(player, player.connection.connection, player.level().dimension()).equals(ZeroDimension.key())) {
            ServerLevel zero = player.server.getLevel(ZeroDimension.key());
            if (zero != null) player.teleportTo(zero, ZeroDimension.START.x, ZeroDimension.START.y,
                    ZeroDimension.START.z, ZeroDimension.START_YAW, ZeroDimension.START_PITCH);
        }
        if (OriginHome.lockedOut(player, player.level().dimension())) OriginHome.returnToOrigin(player);
        enforceOriginGameMode(player);
        OriginNetwork.sync(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (OriginReset.pending(player)) OriginReset.resume(player);
        else {
            var home = event.isEndConquered() ? null : OriginHome.deathFallbackLevel(player);
            if (home != null && player.level() != home) OriginHome.returnToOrigin(player);
            enforceOriginGameMode(player);
            OriginNetwork.sync(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || OriginReset.pending(player)) return;
        if (player.isAlive() && OriginHome.lockedOut(player, event.getTo()) && OriginHome.returnToOrigin(player)) return;
        if (ZeroDimension.key().equals(event.getTo()) && OriginApi.currentOrigin(player).isEmpty()) keepInZero(player);
        if (ZeroDimension.key().equals(event.getFrom())) clear(player);
        OriginNetwork.sync(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void travel(EntityTravelToDimensionEvent event) {
        if (CloudFall.preventTravel(event.getEntity(), event.getDimension())) {
            event.setCanceled(true);
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!permitTravel(player, event.getDimension())) event.setCanceled(true);
    }

    public static boolean permitTravel(ServerPlayer player, ResourceKey<Level> destination) {
        if (OriginReset.pending(player)) return ZeroDimension.key().equals(destination);
        if (OriginHome.lockedOut(player, destination)) return false;
        if (ZeroDimension.key().equals(destination)) {
            if (OriginApi.currentOrigin(player).isPresent()) return false;
            rememberReturnPoint(player);
            return true;
        }
        return !ZeroDimension.contains(player.level()) || OriginApi.currentOrigin(player).isPresent()
                || LEAVING.contains(player);
    }

    public static void rememberReturnPoint(ServerPlayer player) {
        if (ZeroDimension.contains(player.level()) || OriginReset.pending(player)) return;
        CompoundTag point = new CompoundTag();
        point.putString("Level", player.level().dimension().location().toString());
        point.putDouble("X", player.getX());
        point.putDouble("Y", player.getY());
        point.putDouble("Z", player.getZ());
        point.putFloat("Yaw", player.getYRot());
        point.putFloat("Pitch", player.getXRot());
        point.putInt("Mode", player.gameMode.getGameModeForPlayer().getId());
        CompoundTag profile = OriginApi.profile(player);
        profile.put(RETURN, point);
        OriginApi.save(player, profile);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (!ZeroDimension.contains(player.level())) {
            if (!OriginReset.pending(player) && player.isAlive()) {
                if (OriginHome.lockedOut(player, player.level().dimension())) {
                    OriginHome.returnToOrigin(player);
                    return;
                }
                if (player.getY() < player.level().getMinBuildHeight() && OriginSpawnProtection.active(player)) {
                    OriginHome.returnToOrigin(player);
                    return;
                }
            }
            if (player.tickCount % 20 == 0) enforceOriginGameMode(player);
            CloudFall.tick(player);
            return;
        }
        if (OriginReset.pending(player)) {
            keepInZero(player);
            return;
        }
        if (OriginApi.currentOrigin(player).isPresent()) {
            recover(player);
            return;
        }
        keepInZero(player);
        Departure departure = DEPARTURES.get(player);
        if (departure != null) finishWhenReady(player, departure);
    }

    private static void enforceOriginGameMode(ServerPlayer player) {
        var required = AristocratProgress.requiredMode(player);
        if (required != null && player.gameMode.getGameModeForPlayer() != required) player.setGameMode(required);
    }

    private static void keepInZero(ServerPlayer player) {
        if (!player.isSpectator()) player.setGameMode(GameType.SPECTATOR);
        if (player.getCamera() != player) player.setCamera(player);
        if (!player.position().equals(ZeroDimension.START)) {
            player.connection.teleport(ZeroDimension.START.x, ZeroDimension.START.y, ZeroDimension.START.z,
                    ZeroDimension.START_YAW, ZeroDimension.START_PITCH);
        }
        ZeroDimension.lockPose(player);
        player.setDeltaMovement(Vec3.ZERO);
    }

    static OriginNetwork.Status status(ServerPlayer player) {
        return DEPARTURES.containsKey(player) ? OriginNetwork.Status.PREPARING : OriginNetwork.Status.READY;
    }

    static boolean available(MinecraftServer server, ResourceLocation id) {
        if (OriginApi.DUNE.equals(id)) return DuneAirship.available(server);
        var structure = StructureSpawn.forOrigin(id);
        if (structure != null) return structure.available(originLevel(server, id));
        var terrain = OriginSpawn.forOrigin(id);
        if (terrain != null) return terrain.available(server);
        return true;
    }

    static List<OriginDefinition> choices(MinecraftServer server) {
        var preparation = OriginPreparation.current(server);
        if (preparation != null) {
            if (preparation.running()) return List.of();
            if (preparation.preparedCount() > 0) {
                return OriginApi.definitions().stream()
                        .filter(origin -> preparation.offersAfterPreparation(origin.id(), OriginApi.KITCHEN_SINK.equals(origin.id())))
                        .toList();
            }
        }
        return availableChoices(server);
    }

    static List<OriginDefinition> availableChoices(MinecraftServer server) {
        return OriginApi.definitions().stream().filter(origin -> available(server, origin.id())).limit(511).toList();
    }

    static OriginDefinition revealedOrigin(ServerPlayer player) {
        var departure = DEPARTURES.get(player);
        return departure != null && departure.reveal() != null ? departure.origin() : null;
    }

    static void choose(ServerPlayer player, OriginNetwork.Action action, ResourceLocation id) {
        if (!ZeroDimension.contains(player.level()) || OriginReset.pending(player)
                || OriginApi.currentOrigin(player).isPresent()) return;
        var departure = DEPARTURES.get(player);
        if (departure != null) {
            if (action == OriginNetwork.Action.REVEAL_SEEN && departure.reveal() != null && departure.origin().id().equals(id)) {
                departure.reveal().seen = true;
            }
            return;
        }
        switch (action) {
            case BEGIN -> {
                if (OriginApi.RANDOM.equals(id) ? !choices(player.server).isEmpty()
                        : choices(player.server).stream().anyMatch(origin -> origin.id().equals(id))) {
                    HOLDS.put(player, new Hold(id, System.nanoTime()));
                    OriginNetwork.sync(player, OriginNetwork.Status.HOLDING);
                }
            }
            case CANCEL -> {
                Hold hold = HOLDS.get(player);
                if (hold != null && hold.id().equals(id)) HOLDS.remove(player);
            }
            case CONFIRM -> confirm(player, id);
            case REVEAL_SEEN -> {}
        }
    }

    private static void confirm(ServerPlayer player, ResourceLocation id) {
        Hold hold = HOLDS.remove(player);
        long elapsed = hold == null ? -1 : System.nanoTime() - hold.startedAt();
        if (hold == null || !hold.id().equals(id) || elapsed < HOLD_NANOS || elapsed > HOLD_EXPIRY_NANOS) {
            OriginNetwork.sync(player, OriginNetwork.Status.TRY_AGAIN);
            return;
        }
        boolean random = OriginApi.RANDOM.equals(id);
        var origin = random ? roll(player.server) : OriginApi.definition(id).orElse(null);
        if (origin == null) {
            OriginNetwork.sync(player, OriginNetwork.Status.TRY_AGAIN);
            return;
        }
        stage(player, origin, random ? new Reveal() : null);
    }

    private static OriginDefinition roll(MinecraftServer server) {
        var choices = choices(server);
        return choices.isEmpty() ? null : choices.get(ThreadLocalRandom.current().nextInt(choices.size()));
    }

    private static void stage(ServerPlayer player, OriginDefinition origin, Reveal reveal) {
        var preparation = OriginPreparation.current(player.server);
        stage(player, origin, reveal, preparation == null ? null : preparation.landing(origin.id()));
    }

    private static void stage(ServerPlayer player, OriginDefinition origin, Reveal reveal, BlockPos prepared) {
        var id = origin.id();
        var level = originLevel(player.server, id);
        if (level == null) {
            OriginNetwork.sync(player, OriginNetwork.Status.TRY_AGAIN);
            return;
        }
        if (prepared != null) {
            var departure = new Departure(origin, level, prepared, new ChunkPos(prepared), stagingRadius(id),
                    player.server.getTickCount() + SPAWN_TIMEOUT_TICKS, null, reveal, true);
            ticket(player, departure);
            OriginNetwork.sync(player, OriginNetwork.Status.PREPARING);
            return;
        }
        var search = spawnSearch(id, level);
        if (search == null && StructureSpawn.forOrigin(id) != null) {
            OriginNetwork.sync(player, OriginNetwork.Status.TRY_AGAIN);
            return;
        }
        if (search != null) {
            var departure = new Departure(origin, level, null, null, search.chunkRadius(),
                    player.server.getTickCount() + TERRAIN_SEARCH_TIMEOUT_TICKS, search, reveal, false);
            DEPARTURES.put(player, departure);
        } else {
            BlockPos spawn = stagingPosition(id, level);
            var departure = new Departure(origin, level, spawn, new ChunkPos(spawn), stagingRadius(id),
                    player.server.getTickCount() + SPAWN_TIMEOUT_TICKS, null, reveal, false);
            ticket(player, departure);
        }
        OriginNetwork.sync(player, OriginNetwork.Status.PREPARING);
    }

    static ServerLevel originLevel(MinecraftServer server, ResourceLocation id) {
        if (OriginApi.DUNE.equals(id)) return DuneAirship.level(server);
        var terrain = OriginSpawn.forOrigin(id);
        return terrain != null ? terrain.level(server) : server.overworld();
    }

    static SpawnSearch spawnSearch(ResourceLocation id, ServerLevel level) {
        var structure = StructureSpawn.forOrigin(id);
        if (structure != null) return structure.search(level);
        var terrain = OriginSpawn.forOrigin(id);
        return terrain == null ? null : terrain.new Search(level);
    }

    static BlockPos stagingPosition(ResourceLocation id, ServerLevel level) {
        return OriginApi.DUNE.equals(id) ? DuneAirship.stagingPosition(level) : level.getSharedSpawnPos();
    }

    static int stagingRadius(ResourceLocation id) {
        return OriginApi.DUNE.equals(id) ? DuneAirship.CHUNK_RADIUS : SPAWN_RADIUS;
    }

    static boolean chunksReady(ServerLevel level, ChunkPos center, int radius) {
        var chunks = level.getChunkSource();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (chunks.getChunkNow(center.x + dx, center.z + dz) == null) return false;
            }
        }
        return true;
    }

    static BlockPos findLanding(ResourceLocation id, ServerLevel level, BlockPos candidate, SpawnSearch search) {
        if (search != null) return search.landing(level, candidate);
        if (OriginApi.DUNE.equals(id)) return DuneAirship.prepare(level, new ChunkPos(candidate));
        return OriginHome.surfaceLanding(level, candidate);
    }

    private static void finishWhenReady(ServerPlayer player, Departure departure) {
        if (player.server.getTickCount() - departure.deadline() >= 0) {
            clear(player);
            OriginNetwork.sync(player, OriginNetwork.Status.TRY_AGAIN);
            return;
        }
        if (departure.chunk() == null) {
            var candidate = departure.search().nextCandidate(departure.level());
            if (candidate != null) ticket(player, departure.at(candidate));
            else if (departure.search().exhausted()) {
                clear(player);
                OriginNetwork.sync(player, OriginNetwork.Status.TRY_AGAIN);
            }
            return;
        }

        if (!chunksReady(departure.level(), departure.chunk(), departure.chunkRadius())) return;
        if (departure.reveal() != null && !departure.reveal().seen) return;

        var id = departure.origin().id();
        boolean dune = OriginApi.DUNE.equals(id);
        boolean arcane = OriginApi.ARCANE.equals(id);
        var search = departure.search();
        BlockPos spawn;
        if (departure.prepared()) {
            spawn = departure.spawn();
            if (!OriginHome.safeGround(departure.level(), spawn)
                    || !departure.level().getWorldBorder().isWithinBounds(spawn)) {
                clear(player);
                stage(player, departure.origin(), departure.reveal(), null);
                return;
            }
        } else {
            spawn = findLanding(id, departure.level(), departure.spawn(), search);
            if (spawn == null && OriginApi.KITCHEN_SINK.equals(id)) spawn = departure.spawn();
        }
        if (spawn == null) {
            clear(player);
            if (search != null && !search.exhausted()) DEPARTURES.put(player, departure.at(null));
            else OriginNetwork.sync(player, OriginNetwork.Status.TRY_AGAIN);
            return;
        }

        LEAVING.add(player);
        try {
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            player.teleportTo(departure.level(), spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5,
                    dune ? DuneAirship.DECK_HEADING : departure.level().getSharedSpawnAngle(), 0);
        } finally {
            LEAVING.remove(player);
            clear(player);
        }
        if (player.level() != departure.level()) {
            OriginNetwork.sync(player, OriginNetwork.Status.TRY_AGAIN);
            return;
        }

        OriginDefinition origin = departure.origin();
        CompoundTag profile = OriginApi.profile(player);
        profile.remove(WAITING);
        OriginApi.save(player, profile);
        OriginApi.select(player, origin.id());
        boolean aristocrat = OriginApi.ARISTOCRAT.equals(origin.id());
        player.setGameMode(aristocrat ? GameType.ADVENTURE : GameType.SURVIVAL);
        OriginHome.remember(player, spawn, dune ? DuneAirship.DECK_HEADING : departure.level().getSharedSpawnAngle());
        OriginSpawnProtection.begin(player);
        rememberReturnPoint(player);
        var health = player.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.setBaseValue(origin.startingMaxHealth());
            player.setHealth(player.getMaxHealth());
        }
        origin.equipment().forEach((slot, stack) -> {
            var displaced = player.getItemBySlot(slot);
            player.setItemSlot(slot, stack);
            OriginInventory.give(player, displaced);
        });
        OriginApi.starterItems(origin).forEach(stack -> OriginInventory.give(player, stack));
        origin.books().forEach(stack -> BookLibraryNetwork.captureInventoryBook(player, stack));
        if (dune) {
            giveDuneSupplies(player);
            OriginProgression.dune(player);
        }
        if (OriginApi.HELL.equals(origin.id())) {
            giveHellSupplies(player);
            OriginProgression.hell(player);
        }
        if (arcane) {
            giveArcaneSupplies(player);
            OriginProgression.arcane(player);
        }
        if (OriginApi.UMBRAL.equals(origin.id())) {
            giveSupply(player, "projecte:dm_pick", 1);
            OriginProgression.umbral(player);
        }
        if (OriginApi.CLOUD.equals(origin.id())) OriginProgression.cloud(player);
        if (aristocrat) {
            OriginProgression.aristocrat(player);
            giveAristocratSupplies(player);
        }
        OriginNetwork.sync(player);
        MinecraftForge.EVENT_BUS.post(new OriginSelectedEvent(player, origin));
    }

    private static void giveDuneSupplies(ServerPlayer player) {
        var random = player.getRandom();
        OriginInventory.give(player, new ItemStack(Items.SLIME_BALL, random.nextIntBetweenInclusive(8, 16)));
        giveSupply(player, "create:super_glue", random.nextIntBetweenInclusive(4, 8));
        giveSupply(player, "create:andesite_alloy", random.nextIntBetweenInclusive(16, 64));
        giveSupply(player, "waystones:waystone", 1);
    }

    private static void giveHellSupplies(ServerPlayer player) {
        var paxel = supply("mekanismtools:iron_paxel", 1);
        applyLifeMending(paxel, 2);
        OriginInventory.give(player, paxel);
        giveSupply(player, "waystones:blackstone_waystone", 1);
        giveSupply(player, "bloodmagic:altar", 1);
        giveSupply(player, "bloodmagic:weakbloodorb", 1);
        giveSupply(player, "bloodmagic:sacrificialdagger", 1);
    }

    private static void giveArcaneSupplies(ServerPlayer player) {
        var axe = new ItemStack(Items.GOLDEN_AXE);
        axe.enchant(Enchantments.UNBREAKING, 3);
        applyLifeMending(axe, 3);
        OriginInventory.give(player, axe);
    }

    private static void applyLifeMending(ItemStack stack, int level) {
        if (stack.isEmpty()) return;
        var enchantment = ForgeRegistries.ENCHANTMENTS.getValue(LIFE_MENDING);
        if (enchantment != null) stack.enchant(enchantment, level);
    }

    private static void giveAristocratSupplies(ServerPlayer player) {
        giveSupply(player, "crafting_on_a_stick:crafting_table", 1);
        giveSupply(player, "imperium:portable_roh_core", 1);
    }

    private static void giveSupply(ServerPlayer player, String id, int count) {
        OriginInventory.give(player, supply(id, count));
    }

    private static ItemStack supply(String id, int count) {
        var item = ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(id));
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    private static void recover(ServerPlayer player) {
        CompoundTag point = OriginApi.profile(player).getCompound(RETURN);
        ResourceLocation levelId = ResourceLocation.tryParse(point.getString("Level"));
        ServerLevel level = levelId == null ? null : player.server.getLevel(ResourceKey.create(Registries.DIMENSION, levelId));
        if (level == null || ZeroDimension.contains(level) || OriginHome.lockedOut(player, level.dimension())) {
            if (!OriginHome.returnToOrigin(player)) return;
        } else {
            player.teleportTo(level, point.getDouble("X"), point.getDouble("Y"), point.getDouble("Z"),
                    point.getFloat("Yaw"), point.getFloat("Pitch"));
        }
        if (!ZeroDimension.contains(player.level())) player.setGameMode(returnMode(player, point));
    }

    private static GameType returnMode(ServerPlayer player, CompoundTag point) {
        var required = AristocratProgress.requiredMode(player);
        if (required != null) return required;
        return point.contains("Mode") ? GameType.byId(point.getInt("Mode")) : player.server.getDefaultGameType();
    }

    static void freezeForReset(ServerPlayer player) {
        clear(player);
        keepInZero(player);
    }

    static void finishReset(ServerPlayer player) {
        var profile = new CompoundTag();
        profile.putBoolean(WAITING, true);
        OriginApi.save(player, profile);
        OriginReset.setPending(player, false);
    }

    static boolean waitingForSelection(CompoundTag profile) {
        return profile.getBoolean(WAITING);
    }

    private static void ticket(ServerPlayer player, Departure departure) {
        departure.level().getChunkSource().addRegionTicket(SPAWN_TICKET, departure.chunk(), departure.chunkRadius(), player.getUUID());
        DEPARTURES.put(player, departure);
    }

    private static void clear(ServerPlayer player) {
        HOLDS.remove(player);
        Departure departure = DEPARTURES.remove(player);
        if (departure != null && departure.chunk() != null) departure.level().getChunkSource().removeRegionTicket(
                SPAWN_TICKET, departure.chunk(), departure.chunkRadius(), player.getUUID());
    }
}
