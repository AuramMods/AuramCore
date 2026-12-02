package art.arcane.auram.origin;

import art.arcane.auram.Auram;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class OriginPreparation extends SavedData {
    private static final int RADIUS = 5;
    private static final int TIMEOUT_TICKS = 6000;
    private static final String CASTLE_LANDING = "KitchenSinkCastle";
    private static final String CITADEL_LANDING = "CloudCitadel";
    private static final TicketType<ResourceLocation> TICKET = TicketType.create("auram_origin_preparation", ResourceLocation::compareTo);
    private static final Map<MinecraftServer, OriginPreparation> WORLDS = new HashMap<>();
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();

    private final Map<ResourceLocation, BlockPos> ready = new HashMap<>();
    private final ArrayDeque<ResourceLocation> pending = new ArrayDeque<>();
    private int total;
    private Job active;

    private OriginPreparation() {}

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        var server = event.getServer();
        if (!server.isDedicatedServer()) return;
        var preparation = server.overworld().getDataStorage().computeIfAbsent(
                OriginPreparation::load, OriginPreparation::new, "auram_origin_preparation");
        var choices = OriginStart.availableChoices(server).stream().map(OriginDefinition::id).toList();
        preparation.total = choices.size();
        if (preparation.ready.keySet().retainAll(choices)) preparation.setDirty();
        for (var id : choices) {
            if (!preparation.ready.containsKey(id)) preparation.pending.addLast(id);
        }
        WORLDS.put(server, preparation);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        WORLDS.remove(event.getServer());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var server = event.getServer();
        var preparation = current(server);
        if (preparation != null && preparation.running()) preparation.advance(server);
    }

    static OriginPreparation current(MinecraftServer server) {
        return WORLDS.get(server);
    }

    boolean running() {
        return active != null || !pending.isEmpty();
    }

    int preparedCount() {
        return ready.size();
    }

    int total() {
        return total;
    }

    BlockPos landing(ResourceLocation id) {
        return ready.get(id);
    }

    private void advance(MinecraftServer server) {
        if (active == null) {
            var id = pending.removeFirst();
            var level = OriginStart.originLevel(server, id);
            if (level == null) {
                LOGGER.warn("Could not prepare origin {} because its dimension is unavailable", id);
                return;
            }
            var search = OriginStart.spawnSearch(id, level);
            if (search == null && StructureSpawn.forOrigin(id) != null) {
                LOGGER.warn("Could not prepare origin {} because its structure has no placement", id);
                return;
            }
            active = new Job(id, level, search, server.getTickCount() + TIMEOUT_TICKS);
            if (search == null) active.stage(OriginStart.stagingPosition(id, level), OriginStart.stagingRadius(id));
        }

        var job = active;
        if (server.getTickCount() - job.deadline >= 0) {
            finish(null);
        } else if (job.candidate == null) {
            var candidate = job.search.nextCandidate(job.level);
            if (candidate != null) job.stage(candidate, job.search.chunkRadius());
            else if (job.search.exhausted()) finish(null);
        } else if (OriginStart.chunksReady(job.level, job.chunk, job.radius)) {
            if (job.radius == RADIUS) {
                finish(job.candidate);
                return;
            }
            var landing = OriginStart.findLanding(job.id, job.level, job.candidate, job.search);
            if (landing != null) job.stage(landing, RADIUS);
            else if (job.search != null && !job.search.exhausted()) job.clearTicket();
            else finish(null);
        }
    }

    private void finish(BlockPos landing) {
        var job = active;
        job.clearTicket();
        active = null;
        if (landing == null) {
            LOGGER.warn("Could not prepare a safe landing for origin {} in {}", job.id, job.level.dimension().location());
            return;
        }
        ready.put(job.id, landing);
        setDirty();
        LOGGER.info("Prepared origin {} at {} in {} ({}/{})", job.id, landing, job.level.dimension().location(),
                ready.size(), total);
    }

    private static OriginPreparation load(CompoundTag tag) {
        var preparation = new OriginPreparation();
        for (var key : tag.getAllKeys()) {
            var id = switch (key) {
                case CASTLE_LANDING -> OriginApi.KITCHEN_SINK;
                case CITADEL_LANDING -> OriginApi.CLOUD;
                // Legacy entries refer to terrain spawns from before these origins used structures.
                case "auram:kitchen_sink", "auram:cloud" -> null;
                default -> ResourceLocation.tryParse(key);
            };
            if (id != null && tag.contains(key, net.minecraft.nbt.Tag.TAG_LONG)) {
                preparation.ready.put(id, BlockPos.of(tag.getLong(key)));
            }
        }
        return preparation;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ready.forEach((id, landing) -> {
            var key = OriginApi.KITCHEN_SINK.equals(id) ? CASTLE_LANDING
                    : OriginApi.CLOUD.equals(id) ? CITADEL_LANDING : id.toString();
            tag.putLong(key, landing.asLong());
        });
        return tag;
    }

    private static final class Job {
        private final ResourceLocation id;
        private final ServerLevel level;
        private final OriginStart.SpawnSearch search;
        private final int deadline;
        private BlockPos candidate;
        private ChunkPos chunk;
        private int radius;

        private Job(ResourceLocation id, ServerLevel level, OriginStart.SpawnSearch search, int deadline) {
            this.id = id;
            this.level = level;
            this.search = search;
            this.deadline = deadline;
        }

        private void stage(BlockPos pos, int radius) {
            clearTicket();
            candidate = pos;
            chunk = new ChunkPos(pos);
            this.radius = radius;
            level.getChunkSource().addRegionTicket(TICKET, chunk, radius, id);
        }

        private void clearTicket() {
            if (chunk == null) return;
            level.getChunkSource().removeRegionTicket(TICKET, chunk, radius, id);
            candidate = null;
            chunk = null;
        }
    }
}
