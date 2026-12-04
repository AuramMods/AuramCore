package art.arcane.auram.storage;

import org.junit.Test;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

public class RegionCompressionReportTest {
    @Test
    public void decoratesOnlyVoxyRowsButReportsGlobalSavingsOverTheWholeWindow() {
        var report = new RegionCompressionReport();
        report.inventory(2_585_000_000L, Map.of("minecraft:overworld", 2_500_000_000L,
                "minecraft:the_nether", 50_000_000L, "minecraft:the_end", 25_000_000L,
                "aether:the_aether", 10_000_000L));
        report.completed("minecraft:the_nether", 180, 18_000_000L);
        report.completed("minecraft:the_end", 120, 12_000_000L);
        var progress = """
                Voxy Distant Gen 31%
                - overworld: radius 32 → 64 (68%) (gen:c 52 chunks/s)
                - aether: radius 32
                Completed 20k (1): nether""";
        long elapsed = TimeUnit.MINUTES.toNanos(1);
        assertEquals("""
                Voxy Distant Gen 31%, save 2.56 GB, recompress 5.0 chunks/s, 0.50 MB/s freed
                - overworld: radius 32 → 64 (68%) (gen:c 52 chunks/s) [2.50 GB]
                - aether: radius 32 [10.00 MB]
                Completed 20k (1): nether [32.00 MB; recompress 3.0 chunks/s, 0.30 MB/s freed]""", report.decorate(progress, elapsed));
        var next = report.decorate(progress, elapsed);
        assertTrue(next.contains("recompress 0.0 chunks/s, 0.00 MB/s freed"));
        assertTrue(next.contains("nether [32.00 MB]"));
    }
}
