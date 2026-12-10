package art.arcane.auram.emc.core;

import java.nio.file.Path;
import java.util.Map;

/** Offline entry point: {@code java ... OfflineMain <dumpDir>} reads a dump and prints reader statistics. */
public final class OfflineMain {
    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[0]);
        RegistryIndex registry = DumpLoader.registry(dir);
        EconomyGraph graph = new EconomyGraph();
        RecipeReader reader = new RecipeReader(graph, registry, RecipeSchemas.load());
        long start = System.nanoTime();
        DumpLoader.recipes(dir, reader::read);
        System.out.printf("read %d conversions, %d nodes in %.1fs%n", graph.conversions().size(), graph.size(), (System.nanoTime() - start) / 1e9);
        int total = 0, json = 0, generic = 0, skipped = 0;
        for (Map.Entry<String, RecipeReader.TypeStats> e : reader.stats.entrySet()) {
            var s = e.getValue();
            total += s.recipes; json += s.json; generic += s.generic; skipped += s.skipped;
        }
        System.out.printf("recipes %d json %d generic %d skipped %d%n", total, json, generic, skipped);
        reader.stats.entrySet().stream().sorted((a, b) -> b.getValue().skipped - a.getValue().skipped).limit(Integer.parseInt(args.length > 1 ? args[1] : "60"))
                .forEach(e -> System.out.printf("%-50s n=%5d json=%5d gen=%5d skip=%5d %s unknown=%s%n", e.getKey(), e.getValue().recipes,
                        e.getValue().json, e.getValue().generic, e.getValue().skipped, e.getValue().reasons, e.getValue().unknownKeys));
    }
}
