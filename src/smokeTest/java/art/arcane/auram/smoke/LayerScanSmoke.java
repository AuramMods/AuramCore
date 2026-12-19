package art.arcane.auram.smoke;

import art.arcane.auramterrain.util.WorldgenToggles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.placement.CountOnEveryLayerPlacement;
import net.minecraft.world.level.levelgen.placement.PlacementContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

final class LayerScanSmoke {
    private LayerScanSmoke() {}

    static void run(ServerLevel level, List<ChunkAccess> grid) throws IOException {
        var region = new WorldGenRegion(level, grid, ChunkStatus.CARVERS, -1);
        var context = new PlacementContext(region, level.getChunkSource().getGenerator(), Optional.empty());
        var origin = region.getCenter().getWorldPosition();
        var counts = List.of(CountOnEveryLayerPlacement.of(0), CountOnEveryLayerPlacement.of(7),
                CountOnEveryLayerPlacement.of(UniformInt.of(0, 14)), CountOnEveryLayerPlacement.of(256));
        boolean previous = WorldgenToggles.directLayerScan;
        int cases = 0;
        int matched = 0;
        try {
            for (var modifier : counts) {
                for (int trial = 0; trial < 64; trial++) {
                    BlockPos start = origin.offset(trial % 16, 0, (trial / 4) % 16);
                    RandomSource vanillaRandom = RandomSource.create(trial);
                    RandomSource directRandom = RandomSource.create(trial);
                    WorldgenToggles.directLayerScan = false;
                    var vanilla = modifier.getPositions(context, vanillaRandom, start).toList();
                    WorldgenToggles.directLayerScan = true;
                    var direct = modifier.getPositions(context, directRandom, start).toList();
                    if (!vanilla.equals(direct) || vanillaRandom.nextLong() != directRandom.nextLong()) {
                        throw new AssertionError("Layer placement or RNG diverged for trial " + trial);
                    }
                    matched += vanilla.size();
                    cases++;
                }
            }
        } finally {
            WorldgenToggles.directLayerScan = previous;
        }
        if (matched == 0) throw new AssertionError("Layer scan fixture returned no positions");
        Files.writeString(Path.of("auram-layer-scan-pass.txt"), "PASS %d cases, %d positions and identical RNG state%n".formatted(cases, matched));
    }
}
