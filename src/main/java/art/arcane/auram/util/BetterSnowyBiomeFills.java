package art.arcane.auram.util;

import art.arcane.auram.Auram;
import art.arcane.auram.mixin.minecraft.ExistingChunkFutureAccess;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Runs the datapack's scheduled, fire-and-forget biome edits using already-ready chunks. */
@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class BetterSnowyBiomeFills {
    private static final Pattern BATCH = Pattern.compile("fill_(normal|snowy)/fill[0-9]{1,3}");
    private static final int CHECKS_PER_TICK = 128;
    private static final long TICK_BUDGET_NS = 1_000_000L;
    private static final ThreadLocal<Boolean> CAPTURE = new ThreadLocal<>();
    private static final ThreadLocal<ServerLevel> REPLAY = new ThreadLocal<>();
    private static final Map<MinecraftServer, BetterSnowyBiomeFills> SERVERS = new IdentityHashMap<>();

    private final ArrayDeque<Fill> jobs = new ArrayDeque<>();
    private final Map<ChunkKey, ArrayDeque<Fill>> byChunk = new HashMap<>();

    private BetterSnowyBiomeFills() { }

    public static boolean isBatch(ResourceLocation id) {
        return id.getNamespace().equals("better_snowy_biomes") && BATCH.matcher(id.getPath()).matches();
    }

    public static boolean capturing() {
        return CAPTURE.get() != null;
    }

    public static void capture(boolean active) {
        if (active) CAPTURE.set(true);
        else CAPTURE.remove();
    }

    public static boolean replaying(ServerLevel level) {
        return REPLAY.get() == level;
    }

    public static void enqueue(ServerLevel level, BlockPos from, BlockPos to, Consumer<CommandSourceStack> call) {
        int minX = SectionPos.blockToSectionCoord(Math.min(from.getX(), to.getX()));
        int maxX = SectionPos.blockToSectionCoord(Math.max(from.getX(), to.getX()));
        int minZ = SectionPos.blockToSectionCoord(Math.min(from.getZ(), to.getZ()));
        int maxZ = SectionPos.blockToSectionCoord(Math.max(from.getZ(), to.getZ()));
        var cache = level.getChunkSource();
        var keys = new ChunkKey[(maxX - minX + 1) * (maxZ - minZ + 1)];
        int index = 0;
        for (int z = minZ; z <= maxZ; z++) {
            for (int x = minX; x <= maxX; x++) {
                // A command with a chunk outside the existing ticket range fails in vanilla.
                if (!cache.hasChunk(x, z)) return;
                keys[index++] = new ChunkKey(level, ChunkPos.asLong(x, z));
            }
        }

        var queue = SERVERS.computeIfAbsent(level.getServer(), server -> new BetterSnowyBiomeFills());
        for (ChunkKey key : keys) {
            int x = ChunkPos.getX(key.position);
            int z = ChunkPos.getZ(key.position);
            // The public future API also waits on the main thread.
            // Request the existing ticket's work through the native scheduling step.
            if (!queue.byChunk.containsKey(key) && cache.getChunkNow(x, z) == null) {
                ((ExistingChunkFutureAccess) cache).auram$scheduleChunkFuture(x, z, ChunkStatus.FULL, false);
            }
        }

        var job = new Fill(level, keys, call);
        queue.jobs.addLast(job);
        for (ChunkKey key : keys) {
            queue.byChunk.computeIfAbsent(key, unused -> new ArrayDeque<>()).addLast(job);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var queue = SERVERS.get(event.getServer());
        if (queue != null) queue.drain();
    }

    @SubscribeEvent
    public static void reload(OnDatapackSyncEvent event) {
        // Deferred predicates reference the old registry/function state after a reload.
        if (event.getPlayer() == null) SERVERS.remove(event.getPlayerList().getServer());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        SERVERS.remove(event.getServer());
    }

    private void drain() {
        long start = System.nanoTime();
        int limit = Math.min(CHECKS_PER_TICK, jobs.size());
        for (int index = 0; index < limit && System.nanoTime() - start < TICK_BUDGET_NS; index++) {
            Fill job = jobs.removeFirst();
            Readiness readiness = readiness(job);
            if (readiness == Readiness.PENDING) {
                jobs.addLast(job);
                continue;
            }
            for (ChunkKey key : job.chunks) {
                var ordered = byChunk.get(key);
                ordered.remove(job);
                if (ordered.isEmpty()) byChunk.remove(key);
            }
            if (readiness == Readiness.READY) {
                REPLAY.set(job.level);
                try {
                    var source = job.level.getServer().createCommandSourceStack()
                            .withLevel(job.level).withSuppressedOutput();
                    job.call.accept(source);
                } finally {
                    REPLAY.remove();
                }
            }
        }
    }

    private Readiness readiness(Fill job) {
        var cache = job.level.getChunkSource();
        boolean pending = false;
        for (ChunkKey key : job.chunks) {
            int x = ChunkPos.getX(key.position);
            int z = ChunkPos.getZ(key.position);
            if (!cache.hasChunk(x, z)) return Readiness.UNLOADED;
            // Allow unrelated edits to advance while preserving order wherever fills overlap.
            if (byChunk.get(key).peekFirst() != job || cache.getChunkNow(x, z) == null) pending = true;
        }
        return pending ? Readiness.PENDING : Readiness.READY;
    }

    private enum Readiness { READY, PENDING, UNLOADED }

    private record ChunkKey(ServerLevel level, long position) { }

    private record Fill(ServerLevel level, ChunkKey[] chunks, Consumer<CommandSourceStack> call) { }
}
