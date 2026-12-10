package art.arcane.auram.emc.core;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

/** {@code OfflineSolve <dumpDir> <censusDir> <reportDir> [hints.json]}: the full pipeline against a dump. */
public final class OfflineSolve {
    public static void main(String[] args) throws Exception {
        Path dump = Path.of(args[0]);
        RegistryIndex registry = DumpLoader.registry(dump);
        CensusData census = CensusData.load(Path.of(args[1]));
        HintConfig config = HintConfig.load(args.length > 3 ? Path.of(args[3]) : null);
        EconomyRun run = new EconomyRun(registry, census, config).run(sink -> {
            try {
                DumpLoader.recipes(dump, sink);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        run.writeReport(Path.of(args[2]));
        System.out.printf("total %d ms (solve %d ms); report in %s%n", run.totalMillis, run.model.solveMillis, args[2]);
        System.out.print(run.report.text().lines().limit(40).reduce("", (a, b) -> a + b + "\n"));
    }
}
