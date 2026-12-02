package art.arcane.auram.smoke;

import art.arcane.auram.smoke.mixin.PlayerListAccess;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;

/** Exercises vanilla player chunk scheduling on a dedicated server without an external client. */
@Mod.EventBusSubscriber(modid = "auram_patch_smoke")
public final class VoxyPlayerPrioritySmoke {
    private static final boolean ENABLED = "voxy-priority".equals(System.getProperty("auram.smoke"));
    private static final int WINDOW = 160;
    private static final int TARGET_CHUNKS = 25;
    private static final ArrayList<String> SAMPLES = new ArrayList<>();
    private static final ArrayList<String> PHASES = new ArrayList<>();
    private static ServerPlayer player;
    private static EmbeddedChannel channel;
    private static long tickStarted;
    private static long phaseStarted;
    private static String phase = "prime";
    private static int elapsed;
    private static int readyAt = -1;
    private static int maxTickets;
    private static Object generator;
    private static Field activeJobs;
    private static Field ticket;
    private static Field write;
    private static Field backfill;
    private static int maxGenerationJobs;

    private VoxyPlayerPrioritySmoke() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void tickStart(TickEvent.ServerTickEvent event) {
        if (ENABLED && event.phase == TickEvent.Phase.START) tickStarted = System.nanoTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tickEnd(TickEvent.ServerTickEvent event) throws Exception {
        if (!ENABLED || event.phase != TickEvent.Phase.END || tickStarted == 0) return;
        var server = event.getServer();
        long now = System.nanoTime();
        if (generator == null) {
            var serviceClass = Class.forName("me.cortex.voxy.server.ServerLodService");
            var service = field(serviceClass, "current").get(null);
            generator = field(serviceClass, "generator").get(service);
            activeJobs = field(generator.getClass(), "active");
            if (Boolean.getBoolean("auram.smoke.verifyAdaptWatches")) verifyWatchRoots();
        }
        int pendingTickets = sampleGenerationJobs();
        int ready = player == null ? 0 : readyNearPlayer();
        if (phaseStarted == 0) phaseStarted = now;
        elapsed++;
        maxTickets = Math.max(maxTickets, pendingTickets);
        if (ready == TARGET_CHUNKS && readyAt < 0) readyAt = elapsed;
        SAMPLES.add(phase + "," + server.getTickCount() + "," + (now - tickStarted) + "," + pendingTickets + "," + ready);
        switch (phase) {
            case "prime" -> {
                if (pendingTickets >= 4) {
                    next("join", now);
                    join(server);
                } else if (elapsed >= 1800) {
                    throw new IllegalStateException("Voxy never had four in-flight tickets before join");
                }
            }
            case "join" -> {
                if (readyAt >= 0) next("stationary", now);
            }
            case "stationary" -> {
                if (elapsed >= WINDOW && pendingTickets >= 4) {
                    next("teleport", now);
                    teleport(server.overworld(), 1544.5, 1544.5);
                }
            }
            case "teleport" -> {
                if (readyAt >= 0) {
                    next("dimension", now);
                    teleport(server.getLevel(Level.NETHER), 392.5, 392.5);
                }
            }
            case "dimension" -> {
                if (readyAt >= 0) next("recovery", now);
            }
            case "recovery" -> {
                if (elapsed >= WINDOW * 3 || elapsed >= WINDOW && maxGenerationJobs >= 16) finish(server, now);
            }
            default -> throw new IllegalStateException("Unknown phase " + phase);
        }
        if (elapsed >= 1800) throw new IllegalStateException("Timed out during " + phase);
    }

    private static void join(MinecraftServer server) {
        var level = server.overworld();
        player = new ServerPlayer(server, level, new GameProfile(new UUID(0, 111632), "AuramPriority"));
        var connection = new Connection(PacketFlow.SERVERBOUND);
        channel = new EmbeddedChannel(connection);
        new ServerGamePacketListenerImpl(server, connection, player) {
            @Override public void send(Packet<?> packet) { }
        };
        BlockPos spawn = level.getSharedSpawnPos();
        player.moveTo(spawn.getX() + 0.5, Math.max(96, spawn.getY()), spawn.getZ() + 0.5, 0, 0);
        player.getAbilities().flying = true;
        var players = (PlayerListAccess) server.getPlayerList();
        players.auramSmoke$players().add(player);
        players.auramSmoke$playersByUUID().put(player.getUUID(), player);
        level.addNewPlayer(player);
        player.setGameMode(GameType.CREATIVE);
    }

    private static void teleport(ServerLevel target, double x, double z) {
        player.teleportTo(target, x, 108, z, 0, 0);
        target.getChunkSource().move(player);
    }

    private static int sampleGenerationJobs() throws ReflectiveOperationException {
        int tickets = 0;
        int generating = 0;
        for (Object job : ((Map<?, ?>) activeJobs.get(generator)).values()) {
            if (ticket == null) {
                ticket = field(job.getClass(), "ticket");
                write = field(job.getClass(), "write");
                backfill = field(job.getClass(), "backfill");
            }
            if (ticket.get(job) != null) {
                tickets++;
                generating++;
            } else if (!backfill.getBoolean(job) && write.get(job) != null) {
                generating++;
            }
        }
        maxGenerationJobs = Math.max(maxGenerationJobs, generating);
        return tickets;
    }

    private static void verifyWatchRoots() throws Exception {
        var type = Class.forName("art.arcane.adapt.util.config.ConfigHotload");
        var hotload = type.getMethod("current").invoke(null);
        var engine = field(type, "hotloadEngine").get(hotload);
        var roots = (java.util.List<?>) field(engine.getClass(), "directoryWatchers").get(engine);
        if (roots.size() != 3) throw new AssertionError("Expected three Adapt roots, observed " + roots.size());
        Files.writeString(Path.of("adapt-watch-roots.txt"), Integer.toString(roots.size()));
    }

    private static int readyNearPlayer() {
        var cache = player.serverLevel().getChunkSource();
        var center = player.chunkPosition();
        int count = 0;
        for (int z = center.z - 2; z <= center.z + 2; z++) {
            for (int x = center.x - 2; x <= center.x + 2; x++) {
                var chunk = cache.getChunkNow(x, z);
                if (chunk != null && chunk.isLightCorrect()) count++;
            }
        }
        return count;
    }

    private static void next(String name, long now) {
        PHASES.add(phase + "," + elapsed + "," + (now - phaseStarted) + "," + readyAt + "," + maxTickets + "," + maxGenerationJobs);
        System.out.printf("[Voxy priority smoke] %s complete after %d ticks, peak %d Voxy tickets%n", phase, elapsed, maxTickets);
        phase = name;
        phaseStarted = now;
        elapsed = 0;
        readyAt = -1;
        maxTickets = 0;
        maxGenerationJobs = 0;
    }

    private static void finish(MinecraftServer server, long now) throws Exception {
        next("finish", now);
        SAMPLES.add(0, "phase,tick,active_ns,voxy_tickets,ready");
        PHASES.add(0, "phase,ticks,elapsed_ns,nearby_ready_tick,peak_voxy_tickets,peak_generation_jobs");
        Files.write(Path.of("voxy-priority-ticks.csv"), SAMPLES);
        Files.write(Path.of("voxy-priority-phases.csv"), PHASES);
        var players = (PlayerListAccess) server.getPlayerList();
        players.auramSmoke$players().remove(player);
        players.auramSmoke$playersByUUID().remove(player.getUUID());
        player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        channel.finishAndReleaseAll();
        Files.writeString(Path.of("auram-voxy-priority-pass.txt"), "Completed all foreground request phases");
        server.halt(false);
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
