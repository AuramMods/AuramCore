package art.arcane.auram.client.launch;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Map;

import static org.junit.Assert.*;

public class LaunchProgressTest {
    @Rule public final TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void samplesOnlyNewCompleteCurrentLaunchLinesAndHashesStableContent() throws Exception {
        var path = temp.newFile("latest.log").toPath();
        long processStart = Instant.parse("2026-11-29T23:59:59Z").toEpochMilli();
        var tail = new LaunchLog(path, ZoneOffset.UTC, processStart);
        var entries = new ArrayList<LaunchLog.Entry>();

        Files.writeString(path, line("28Nov2026 23:59:59.500", "old", "Outdated") + "\r\n"
                + line("29Nov2026 23:59:59.500", "worker-1", "Loaded test.jar%502 in 0.34 s") + "\r\n"
                + "\tat some.Exception.stacktrace\n"
                + line("30Nov2026 00:00:00.500", "worker-4", "Loaded test.jar%78 in 1.95 s"));
        tail.readNew(entries::add);
        assertEquals(1, entries.size());
        Files.writeString(path, "\n", java.nio.file.StandardOpenOption.APPEND);
        tail.readNew(entries::add);
        tail.readNew(entries::add);
        assertEquals(2, entries.size());
        assertEquals(entries.get(0).hash(), entries.get(1).hash());
        assertEquals(1_000, entries.get(1).timestamp() - entries.get(0).timestamp());
    }

    @Test
    public void excludesAllProgressDiagnosticsFromTheLaunchSignature() {
        String prefix = "[29Nov2026 23:59:59.500] [Auram launch progress/INFO] [";
        assertNull(LaunchLog.parse(prefix + "Auram Launch Progress/]: Launch progress: 25.0% estimated, 10.0% shown", ZoneOffset.UTC));
        assertNull(LaunchLog.parse(prefix + "Auram Launch Progress/STARTUP]: Launch progress: 50.0% estimated, 20.0% shown", ZoneOffset.UTC));
        assertNotNull(LaunchLog.parse(prefix + "Another Logger/]: Launch progress: 50.0% estimated", ZoneOffset.UTC));
    }

    @Test
    public void discardsRepeatsEvenOutsideSampledLinesAndLimitsEachSecond() {
        var capture = new LaunchSignature.Capture();
        for (long hash = 1; hash <= 52; hash++) capture.record(1_000 + hash, hash);
        capture.record(1_750, 1);
        capture.record(2_050, 2);
        capture.record(2_200, 51);
        capture.record(2_400, 90);
        var result = capture.finish(4_001, LaunchSignature.EMPTY);
        assertEquals(49, result.anchors().size());
        assertFalse(result.anchors().containsKey(1L));
        assertFalse(result.anchors().containsKey(2L));
        assertFalse(result.anchors().containsKey(51L));
        assertFalse(result.anchors().containsKey(52L));
        assertEquals(1_399L, result.anchors().get(90L).longValue());
    }

    @Test
    public void foldsNewTimingsHalfwayIntoTheSignatureAndMatchesByHistoricalProgress() throws Exception {
        var old = new LaunchSignature(10_000, Map.of(1L, 2_000L, 2L, 4_000L, 3L, 8_000L));
        var capture = new LaunchSignature.Capture();
        capture.record(10_000, 8);
        capture.record(16_000, 1);
        capture.record(25_000, 2);
        capture.record(34_000, 4);
        var learned = capture.finish(40_000, old);

        assertEquals(0.2, old.progress(1), 1e-10);
        assertEquals(0.4, old.progress(2), 1e-10);
        assertEquals(0, old.progress(123), 0);
        assertEquals(20_000, learned.durationMillis());
        assertEquals(Map.of(8L, 0L, 1L, 4_000L, 2L, 9_500L, 4L, 16_000L), learned.anchors());

        var path = temp.newFolder().toPath().resolve("auram-launch-progress.tsv");
        old.write(path);
        learned.write(path);
        assertEquals(learned, LaunchSignature.read(path));
        Files.writeString(path, "auram-launch-v1\t20000\n4000\tnot-a-hash\n");
        assertEquals(LaunchSignature.EMPTY, LaunchSignature.read(path));
    }

    @Test
    public void loadingAttemptsShareTheLogButKeepIndependentSignatures() throws Exception {
        var game = temp.newFolder().toPath();
        var logs = Files.createDirectory(game.resolve("logs"));
        var latest = logs.resolve("latest.log");
        long start = Instant.parse("2026-11-30T00:00:00Z").toEpochMilli();
        long connected = LaunchLog.hash("auram-load-checkpoint", "CONNECTED");
        var joinPath = logs.resolve(ProgressSampler.Workload.SERVER_JOIN.fileName);
        var firstJoin = new LaunchSignature(10_000L, Map.of(connected, 4_000L));
        firstJoin.write(joinPath);
        Files.writeString(latest, line("29Nov2026 23:59:59.000", "main", "Before join") + "\n"
                + line("30Nov2026 00:00:03.000", "main", "Joined another server") + "\n");
        var log = new LaunchLog(latest, ZoneOffset.UTC, start - 10_000L);

        var join = new ProgressSampler(log, game, ProgressSampler.Workload.SERVER_JOIN, start);
        join.checkpoint("CONNECTED", start + 2_000);
        assertTrue(join.update(1_000_000_000L, () -> 0, false));
        assertEquals(0.04F, join.displayed(), 1e-6F);
        assertFalse(join.update(2_000_000_000L, () -> -1, false));
        assertEquals(firstJoin, LaunchSignature.read(joinPath));

        long worldStart = start + 12_000;
        Files.writeString(latest, line("30Nov2026 00:00:06.000", "main", "Server let the player in") + "\n"
                + line("30Nov2026 00:00:14.000", "main", "Loading a new local world") + "\n"
                + line("30Nov2026 00:00:19.000", "main", "After world creation") + "\n",
                java.nio.file.StandardOpenOption.APPEND);
        var success = new ProgressSampler(log, game, ProgressSampler.Workload.SERVER_JOIN, start + 4_000);
        success.checkpoint("CONNECTED", start + 5_000);
        assertFalse(success.update(2_100_000_000L, () -> start + 10_000, false));
        var learnedJoin = LaunchSignature.read(joinPath);
        assertEquals(8_000, learnedJoin.durationMillis());
        assertEquals(Map.of(connected, 2_500L,
                LaunchLog.hash("example/", "Server let the player in"), 2_667L), learnedJoin.anchors());

        var create = new ProgressSampler(log, game, ProgressSampler.Workload.WORLD_CREATE, worldStart);
        create.checkpoint("GENERATING_TERRAIN", worldStart + 3_000);
        assertFalse(create.update(3_000_000_000L, () -> worldStart + 6_000, false));

        var created = LaunchSignature.read(logs.resolve(ProgressSampler.Workload.WORLD_CREATE.fileName));
        assertEquals(6_000L, created.durationMillis());
        assertEquals(Map.of(LaunchLog.hash("example/", "Loading a new local world"), 2_000L,
                LaunchLog.hash("auram-load-checkpoint", "GENERATING_TERRAIN"), 3_000L), created.anchors());
        assertEquals(learnedJoin, LaunchSignature.read(joinPath));
        assertFalse(Files.exists(logs.resolve(ProgressSampler.Workload.WORLD_LOAD.fileName)));
        assertFalse(Files.exists(logs.resolve(ProgressSampler.Workload.SERVER_STARTUP.fileName)));
        assertFalse(Files.exists(logs.resolve(ProgressSampler.Workload.CLIENT_STARTUP.fileName)));
    }

    @Test
    public void packSeedsAreReadOnlyAndLearnedTimingsWinAfterUpdates() throws Exception {
        var game = temp.newFolder().toPath();
        var logs = Files.createDirectory(game.resolve("logs"));
        var seeds = Files.createDirectories(game.resolve("config/auram/loading-progress"));
        var workload = ProgressSampler.Workload.WORLD_LOAD;
        var seed = seeds.resolve(workload.fileName);
        var learned = logs.resolve(workload.fileName);
        long checkpoint = LaunchLog.hash("auram-load-checkpoint", "GENERATING_TERRAIN");

        var initial = new LaunchSignature(10_000, Map.of(checkpoint, 4_000L));
        initial.write(seed);
        Files.writeString(learned, "invalid local snapshot");
        var log = new LaunchLog(logs.resolve("latest.log"), ZoneOffset.UTC, 0);
        var first = new ProgressSampler(log, game, workload, 1_000);
        first.checkpoint("GENERATING_TERRAIN", 3_000);
        assertTrue(first.update(1_000_000_000L, () -> 0, false));
        assertEquals(0.04F, first.displayed(), 1e-6F);
        assertFalse(first.update(2_000_000_000L, () -> 7_000, false));
        assertEquals(initial, LaunchSignature.read(seed));
        assertEquals(new LaunchSignature(8_000, Map.of(checkpoint, 3_000L)), LaunchSignature.read(learned));

        new LaunchSignature(10_000, Map.of(checkpoint, 9_000L)).write(seed);
        var next = new ProgressSampler(log, game, workload, 10_000);
        next.checkpoint("GENERATING_TERRAIN", 11_000);
        assertTrue(next.update(3_000_000_000L, () -> 0, false));
        assertEquals(0.0375F, next.displayed(), 1e-6F);
    }

    @Test
    public void progressChasesTheTargetByTenPercentAndNeverMovesBackward() {
        assertEquals(0.05, LaunchProgress.chase(0, 0.5), 1e-10);
        assertEquals(0.095, LaunchProgress.chase(0.05, 0.5), 1e-10);
        assertEquals(0.095, LaunchProgress.chase(0.095, 0.02), 1e-10);
    }

    private static String line(String date, String thread, String message) {
        return "[" + date + "] [" + thread + "/INFO] [example/]: " + message;
    }
}
