package art.arcane.auram.smoke;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.LongAdder;

/**
 * Drives a real Chunky pregen on a disposable full-pack server and measures sustained FULL throughput.
 * Warmup begins once a target chunk reaches FULL, not when the Chunky command returns.
 */
@Mod.EventBusSubscriber(modid = "auram_patch_smoke")
public final class ChunkyBenchSmoke {
    public static final boolean ENABLED = "chunky-bench".equals(System.getProperty("auram.smoke"));
    private static final int CENTER_X = Integer.getInteger("auram.smoke.chunkyCenterX", 24000);
    private static final int CENTER_Z = Integer.getInteger("auram.smoke.chunkyCenterZ", 24000);
    private static final int RADIUS = Integer.getInteger("auram.smoke.chunkyRadius", 6000);
    private static final int WARMUP_SECONDS = Integer.getInteger("auram.smoke.chunkyWarmupSeconds", 60);
    private static final int MEASURE_SECONDS = Integer.getInteger("auram.smoke.chunkyMeasureSeconds", 300);
    private static final int START_DELAY_TICKS = 40;
    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();
    private static final LongAdder newChunks = new LongAdder();
    private static final List<String> samples = new ArrayList<>();
    private static MinecraftServer server;
    private static int ticks;
    private static long chunkyStarted;
    private static long warmupStarted;
    private static WorldgenMailboxProbe.Snapshot windowStart;
    private static Instant windowStartedAt;
    private static long windowChunks;
    private static long windowProcessCpuNs;
    private static long windowWorkerCpuNs;
    private static long lastSampleSecond = -1;
    private static boolean finished;

    private ChunkyBenchSmoke() {}

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (ENABLED) server = event.getServer();
    }

    @SubscribeEvent
    public static void chunkLoaded(ChunkEvent.Load event) {
        if (!ENABLED || chunkyStarted == 0 || !event.isNewChunk()) return;
        // Count only the requested square, so a resumed stale task can never pass for this run.
        var pos = event.getChunk().getPos();
        if (Math.abs(pos.getMiddleBlockX() - CENTER_X) > RADIUS + 16 || Math.abs(pos.getMiddleBlockZ() - CENTER_Z) > RADIUS + 16) return;
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD
                && event.getChunk() instanceof LevelChunk) {
            newChunks.increment();
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) throws IOException {
        if (!ENABLED || server == null || finished || event.phase != TickEvent.Phase.END) return;
        ticks++;
        if (chunkyStarted == 0) {
            if (ticks < START_DELAY_TICKS) return;
            for (String command : new String[]{"chunky cancel", "chunky confirm", "chunky world minecraft:overworld", "chunky shape square",
                    "chunky center " + CENTER_X + " " + CENTER_Z, "chunky radius " + RADIUS, "chunky start", "chunky confirm"}) {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
            }
            chunkyStarted = System.nanoTime();
            return;
        }
        long now = System.nanoTime();
        long sinceStart = now - chunkyStarted;
        long count = newChunks.sum();
        if (warmupStarted == 0 && count > 0) warmupStarted = now;
        var mailbox = WorldgenMailboxProbe.snapshot();
        if (windowStart == null && warmupStarted != 0 && now - warmupStarted >= WARMUP_SECONDS * 1_000_000_000L) {
            windowStart = mailbox;
            windowStartedAt = Instant.now();
            windowChunks = count;
            windowProcessCpuNs = processCpu();
            windowWorkerCpuNs = workerCpu();
            AquiferReuseProbe.beginColdRun();
        }
        long second = sinceStart / 1_000_000_000L;
        if (second != lastSampleSecond) {
            lastSampleSecond = second;
            samples.add(second + "," + count + "," + mailbox.busyNanos() + "," + processCpu());
            if (second % 15 == 0) {
                System.out.println("Chunky bench " + second + "s new chunks " + count);
            }
        }
        if (windowStart != null && mailbox.timeNanos() - windowStart.timeNanos() >= MEASURE_SECONDS * 1_000_000_000L) {
            finish(mailbox);
        }
    }

    private static long processCpu() {
        var os = ManagementFactory.getOperatingSystemMXBean();
        return os instanceof com.sun.management.OperatingSystemMXBean bean ? bean.getProcessCpuTime() : -1;
    }

    private static long workerCpu() {
        long total = 0;
        for (ThreadInfo info : THREADS.getThreadInfo(THREADS.getAllThreadIds())) {
            if (info == null || !info.getThreadName().startsWith("Worker-Main")) continue;
            long cpu = THREADS.getThreadCpuTime(info.getThreadId());
            if (cpu > 0) total += cpu;
        }
        return total;
    }

    private static void finish(WorldgenMailboxProbe.Snapshot end) throws IOException {
        finished = true;
        Instant windowEndedAt = Instant.now();
        double seconds = (end.timeNanos() - windowStart.timeNanos()) / 1e9;
        long chunks = newChunks.sum() - windowChunks;
        long mailbox = end.busyNanos() - windowStart.busyNanos();
        long process = processCpu() - windowProcessCpuNs;
        long workers = workerCpu() - windowWorkerCpuNs;
        String json = String.format(Locale.ROOT, """
                {
                  "window_started_at": "%s",
                  "window_ended_at": "%s",
                  "window_seconds": %.3f,
                  "full_chunks": %d,
                  "full_chunks_per_second": %.3f,
                  "worldgen_mailbox_busy_seconds": %.3f,
                  "worldgen_mailbox_occupancy": %.4f,
                  "worldgen_mailbox_tasks": %d,
                  "process_cpu_cores": %.3f,
                  "worker_cpu_cores": %.3f,
                  "available_processors": %d,
                  "seconds_until_first_full": %.3f,
                  "warmup_seconds": %d,
                  "center": [%d, %d],
                  "radius": %d
                }
                """, windowStartedAt, windowEndedAt, seconds, chunks, chunks / seconds, mailbox / 1e9, mailbox / 1e9 / seconds,
                end.tasks() - windowStart.tasks(), process / 1e9 / seconds, workers / 1e9 / seconds,
                Runtime.getRuntime().availableProcessors(), (warmupStarted - chunkyStarted) / 1e9,
                WARMUP_SECONDS, CENTER_X, CENTER_Z, RADIUS);
        samples.add(0, "second,new_chunks,mailbox_busy_ns,process_cpu_ns");
        Files.write(Path.of("chunky-bench-samples.csv"), samples);
        AquiferReuseProbe.write(Path.of("worldgen-stage-cpu.csv"));
        Files.writeString(Path.of("chunky-bench.json"), json);
        System.out.println("Chunky bench result " + json);
        // The server halts without running the JVM's dump-on-exit, so save any active recording here.
        for (var recording : jdk.jfr.FlightRecorder.getFlightRecorder().getRecordings()) {
            recording.dump(Path.of("profile-" + recording.getId() + ".jfr"));
        }
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "chunky cancel");
        server.halt(false);
    }
}
