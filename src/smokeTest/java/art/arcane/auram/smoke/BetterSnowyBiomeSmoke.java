package art.arcane.auram.smoke;

import com.google.gson.GsonBuilder;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.timers.FunctionCallback;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class BetterSnowyBiomeSmoke {
    private static final ResourceLocation NORMAL = ResourceLocation.tryParse("better_snowy_biomes:fill_normal/fill0");
    private static final ResourceLocation SNOWY = ResourceLocation.tryParse("better_snowy_biomes:fill_snowy/fill0");
    private static final ResourceLocation MAIN = ResourceLocation.tryParse("better_snowy_biomes:main");
    private static final int Y = 72;

    static void run(MinecraftServer server) throws Exception {
        boolean control = Boolean.getBoolean("auram.smoke.snowyControl");
        var manager = server.getFunctions();
        var level = server.overworld();
        var events = server.getWorldData().overworldData().getScheduledEvents();
        var cache = level.getChunkSource();
        var registry = level.registryAccess().registryOrThrow(Registries.BIOME);
        var slopes = registry.getHolderOrThrow(Biomes.SNOWY_SLOPES);
        var taiga = registry.getHolderOrThrow(Biomes.SNOWY_TAIGA);
        var players = List.of(
                new ServerPlayer(server, level, new GameProfile(new UUID(0, 601), "SnowyWest")),
                new ServerPlayer(server, level, new GameProfile(new UUID(0, 602), "SnowyEast")));

        check(manager.get(NORMAL).orElseThrow().getEntries().length == 8, "installed dry batch has eight commands");
        check(manager.get(SNOWY).orElseThrow().getEntries().length == 40, "installed rainy batch has forty commands");
        List<Double> coldTimes = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            var west = new ChunkPos(200 + i * 24, -200);
            var east = new ChunkPos(west.x + 1, west.z);
            LevelChunk ready = level.getChunk(west.x, west.z);
            seed(level, ready, slopes);
            placePlayers(players, west);
            cache.addRegionTicket(TicketType.FORCED, east, 2, east);
            ((ChunkCacheProbe) cache).auramSmoke$runDistanceManagerUpdates();
            check(cache.hasChunk(east.x, east.z) && cache.getChunkNow(east.x, east.z) == null,
                    "cross-border fixture starts with a pending FULL chunk");
            if (!control) PatchSmokeMod.forbiddenChunkLookups.add(east.toLong());
            try {
                long start = System.nanoTime();
                playersPresent(server, players, () -> new FunctionCallback(NORMAL).handle(server, events, level.getGameTime()));
                coldTimes.add((System.nanoTime() - start) / 1_000_000.0);
                tickEnd(server);
                if (!control) {
                    check(cache.getChunkNow(east.x, east.z) == null, "scheduled fill did not resolve the future synchronously");
                    check(rawBiome(ready, west, 12) == slopes, "whole cross-border edit deferred until ready");
                } else {
                    check(cache.getChunkNow(east.x, east.z) != null, "stock scheduled fill completed the pending future");
                }
            } finally {
                PatchSmokeMod.forbiddenChunkLookups.clear();
            }
            level.getChunk(east.x, east.z);
            if (!control) PatchSmokeMod.forbiddenChunkLookups.add(east.toLong());
            try {
                tickEnd(server);
            } finally {
                PatchSmokeMod.forbiddenChunkLookups.clear();
            }
            check(rawBiome(ready, west, 12) == taiga, "scheduled edit persisted after the second chunk became ready");
            check(rawBiome(ready, west, 0) == slopes, "untargeted quart stays unchanged");
            cache.removeRegionTicket(TicketType.FORCED, east, 2, east);
        }

        var weatherWest = new ChunkPos(0, 0);
        LevelChunk west = level.getChunk(0, 0);
        LevelChunk east = level.getChunk(1, 0);
        placePlayers(players, weatherWest);
        seed(level, west, taiga);
        seed(level, east, taiga);
        long now = level.getGameTime();
        for (boolean raining : new boolean[] {true, false}) {
            level.setWeatherParameters(raining ? 0 : 400, raining ? 400 : 0, raining, false);
            level.setRainLevel(raining ? 1.0f : 0.0f);
            manager.execute(manager.get(MAIN).orElseThrow(), manager.getGameLoopSender());
            check(events.getEventsIds().contains((raining ? SNOWY : NORMAL).toString()), "weather picks matching installed batch");
            playersPresent(server, players, () -> events.tick(server, now + 1));
            tickEnd(server);
            Holder<Biome> expected = raining ? slopes : taiga;
            check(rawBiome(west, weatherWest, 12) == expected, "weather replaces overlapping west quart");
            check(rawBiome(east, new ChunkPos(1, 0), 4) == expected, "weather replaces east quart targeted only by the second player");
        }

        playersPresent(server, players, () -> new FunctionCallback(SNOWY).handle(server, events, now));
        var reloaded = server.reloadResources(server.getPackRepository().getSelectedIds());
        server.managedBlock(reloaded::isDone);
        reloaded.join();
        tickEnd(server);
        if (!control) check(rawBiome(west, weatherWest, 12) == taiga, "reload discarded the queued predicate from the old pack");
        playersPresent(server, players, () -> new FunctionCallback(NORMAL).handle(server, events, now));
        tickEnd(server);
        check(rawBiome(west, weatherWest, 12) == taiga, "fresh scheduled batch executes after reload");
        int changed = server.getCommands().getDispatcher().execute(
                "fillbiome 8 72 0 12 72 0 minecraft:snowy_slopes replace minecraft:snowy_taiga",
                server.createCommandSourceStack().withSuppressedOutput());
        check(changed == 2 && rawBiome(west, weatherWest, 12) == slopes, "admin command still returns its synchronous result");

        Files.writeString(Path.of("snowy-biomes-benchmark.json"), new GsonBuilder().setPrettyPrinting().create()
                .toJson(Map.of("scheduled_cold_batch_ms", coldTimes, "reference", control,
                        "synchronous_pending_lookups_forbidden", !control, "cases", coldTimes.size())));
    }

    static final class Replay {
        private final MinecraftServer server;
        private final ServerLevel level;
        private final List<ServerPlayer> players;
        private final List<Double> times = new ArrayList<>();
        private int readyDuringCallback;

        Replay(MinecraftServer server) {
            this.server = server;
            level = server.overworld();
            players = List.of(new ServerPlayer(server, level, new GameProfile(new UUID(0, 611), "SnowyReplayA")),
                    new ServerPlayer(server, level, new GameProfile(new UUID(0, 612), "SnowyReplayB")));
            server.getFunctions().get(NORMAL).orElseThrow();
            server.getFunctions().get(SNOWY).orElseThrow();
        }

        void onColdRequest(ChunkPos request) {
            var cache = level.getChunkSource();
            ((ChunkCacheProbe) cache).auramSmoke$runDistanceManagerUpdates();
            if (!cache.hasChunk(request.x, request.z) || cache.getChunkNow(request.x, request.z) != null) return;

            // The first scheduled box from each position is inside this newly requested chunk.
            double x = request.getMinBlockX() + 256.5;
            double z = request.getMinBlockZ() + 256.5;
            players.get(0).setPos(x, Y, z);
            players.get(1).setPos(x + 4, Y, z);
            var callback = new FunctionCallback(times.size() % 2 == 0 ? NORMAL : SNOWY);
            var events = server.getWorldData().overworldData().getScheduledEvents();
            long start = System.nanoTime();
            playersPresent(server, players, () -> callback.handle(server, events, level.getGameTime()));
            times.add((System.nanoTime() - start) / 1e6);
            if (cache.getChunkNow(request.x, request.z) != null) readyDuringCallback++;
        }

        Map<String, Object> metrics() {
            return Map.of("cold_batches", times.size(), "full_chunk_ready_during_callback", readyDuringCallback,
                    "callback_ms", times);
        }
    }

    private static void tickEnd(MinecraftServer server) {
        MinecraftForge.EVENT_BUS.post(new TickEvent.ServerTickEvent(TickEvent.Phase.END, () -> true, server));
    }

    private static void seed(ServerLevel level, LevelChunk chunk, Holder<Biome> biome) {
        chunk.fillBiomesFromNoise((x, y, z, sampler) -> biome, level.getChunkSource().randomState().sampler());
    }

    private static Holder<Biome> rawBiome(LevelChunk chunk, ChunkPos pos, int offsetX) {
        return chunk.getNoiseBiome(QuartPos.fromBlock(pos.getMinBlockX() + offsetX), QuartPos.fromBlock(Y),
                QuartPos.fromBlock(pos.getMinBlockZ()));
    }

    private static void placePlayers(List<ServerPlayer> players, ChunkPos target) {
        players.get(0).setPos(target.getMinBlockX() + 264.5, Y, target.getMinBlockZ() + 256.5);
        players.get(1).setPos(target.getMinBlockX() + 268.5, Y, target.getMinBlockZ() + 256.5);
    }

    private static void playersPresent(MinecraftServer server, List<ServerPlayer> players, Runnable run) {
        List<ServerPlayer> online = ObfuscationReflectionHelper.getPrivateValue(
                PlayerList.class, server.getPlayerList(), "f_11196_");
        online.addAll(players);
        try {
            run.run();
        } finally {
            online.removeAll(players);
        }
    }

    private static void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
    }
}
