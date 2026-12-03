import jdk.jfr.consumer.RecordingFile;

import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class WorldgenWindowProfile {
    private static final Map<String, String> TARGETS = Map.ofEntries(
            Map.entry("bwg_arch", ".arch.ArchStructure."),
            Map.entry("dreamtinker_scatter_ore", "ScatterReplaceOreFeature"),
            Map.entry("lithostitched_jigsaw", "AlternateJigsawGenerator"),
            Map.entry("nether_fossil", "NetherFossilStructure."),
            Map.entry("quark_deferred_feature", "DeferredFeature"),
            Map.entry("sculk_patch", "SculkPatchFeature"),
            Map.entry("count_on_every_layer", "CountOnEveryLayerPlacement"),
            Map.entry("noise_chunk_constructor", "NoiseChunk.<init>"),
            Map.entry("density_mapping", "NoiseMappingScope."),
            Map.entry("structure_biome_scan", "TerrainBatch.intersectsBiomes"),
            Map.entry("surface_biome_dither", "DitheringBiomeAccess"));

    private record Samples(long inclusive, long self) {
        Samples add(boolean atTop) {
            return new Samples(inclusive + 1, self + (atTop ? 1 : 0));
        }
    }

    public static void main(String[] args) throws Exception {
        boolean hotspots = args.length == 4 && args[3].equals("--hotspots");
        if (args.length != 3 && !hotspots) {
            throw new IllegalArgumentException("Usage: java tools/WorldgenWindowProfile.java profile.jfr window-start-UTC window-end-UTC [--hotspots]");
        }
        var start = Instant.parse(args[1]);
        var end = Instant.parse(args[2]);
        if (!start.isBefore(end)) throw new IllegalArgumentException("End timestamp must be after start");
        var counts = new LinkedHashMap<String, Samples>();
        var leaves = new LinkedHashMap<String, Map<String, Long>>();
        var targets = TARGETS.entrySet().stream().sorted(Map.Entry.comparingByKey()).toList();
        for (var target : targets) counts.put(target.getKey(), new Samples(0, 0));
        long workerSamples = 0, truncated = 0;
        try (var recording = new RecordingFile(Path.of(args[0]))) {
            while (recording.hasMoreEvents()) {
                var event = recording.readEvent();
                if (!event.getEventType().getName().equals("jdk.ExecutionSample")
                        || event.getStartTime().isBefore(start) || !event.getStartTime().isBefore(end)) continue;
                var thread = event.getThread("sampledThread");
                String threadName = thread == null ? null : thread.getJavaName();
                if (threadName == null || !threadName.startsWith("Worker-Main")) continue;
                var stack = event.getStackTrace();
                if (stack == null || stack.getFrames().isEmpty()) continue;
                workerSamples++;
                if (stack.isTruncated()) truncated++;
                long seen = 0;
                var frames = stack.getFrames();
                for (int depth = 0; depth < frames.size(); depth++) {
                    var method = frames.get(depth).getMethod();
                    String type = method.getType().getName();
                    String frameName = type + "." + method.getName();
                    for (int index = 0; index < targets.size(); index++) {
                        var target = targets.get(index);
                        long bit = 1L << index;
                        boolean matches = frameName.contains(target.getValue()) || target.getKey().equals("density_mapping")
                                && (method.getName().equals("mapAll") || method.getName().equals("m_207456_"));
                        if ((seen & bit) == 0 && matches) {
                            counts.put(target.getKey(), counts.get(target.getKey()).add(depth == 0));
                            if (hotspots) {
                                var leaf = frames.get(0).getMethod();
                                leaves.computeIfAbsent(target.getKey(), ignored -> new HashMap<>())
                                        .merge(leaf.getType().getName() + "." + leaf.getName(), 1L, Long::sum);
                            }
                            seen |= bit;
                        }
                    }
                }
            }
        }
        if (workerSamples == 0) throw new IllegalStateException("No worker samples in the measured window");
        System.out.println("worker_samples,truncated_stacks,target,inclusive_samples,self_samples,inclusive_percent");
        for (var entry : counts.entrySet()) {
            var samples = entry.getValue();
            System.out.printf(Locale.ROOT, "%d,%d,%s,%d,%d,%.3f%n", workerSamples, truncated, entry.getKey(),
                    samples.inclusive(), samples.self(), 100.0 * samples.inclusive() / workerSamples);
        }
        if (hotspots) {
            System.err.println("target,leaf,samples");
            leaves.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> entry.getValue()
                    .entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                            .thenComparing(Map.Entry.comparingByKey())).limit(10).forEach(leaf ->
                            System.err.printf("%s,%s,%d%n", entry.getKey(), leaf.getKey(), leaf.getValue())));
        }
    }
}
