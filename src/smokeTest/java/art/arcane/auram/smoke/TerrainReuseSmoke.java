package art.arcane.auram.smoke;

import art.arcane.auramterrain.util.NoiseRouterCapabilities;
import art.arcane.auramterrain.util.TerrainCell;
import art.arcane.auramterrain.util.WorldgenToggles;
import com.google.gson.GsonBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * Pooled terrain samplers must answer exactly like freshly constructed ones. Each pooled cell is
 * opened right after another cell elsewhere was released, so it is always a moved sampler.
 */
public final class TerrainReuseSmoke {
    private static final int POSITIONS = 160;

    private TerrainReuseSmoke() {}

    public static void run(ServerLevel level) throws Exception {
        var generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        Field noiseField = TerrainCell.class.getDeclaredField("noise");
        noiseField.setAccessible(true);
        boolean before = WorldgenToggles.reuseTerrainNoise;
        boolean routerBefore = WorldgenToggles.reuseRouterWrappers;
        boolean compareRouter = Boolean.getBoolean("auram.smoke.checkRouterInterning");
        int routerSources = 0;
        long states = 0, flags = 0, heights = 0, surfaces = 0, bounded = 0, reused = 0;
        try {
            for (long seed : new long[]{104729, 17, -880_301_244_113L}) {
                RandomState state = seed == level.getSeed() ? level.getChunkSource().randomState()
                        : RandomState.create(generator.generatorSettings().value(),
                                level.registryAccess().lookupOrThrow(Registries.NOISE), seed);
                if (compareRouter) {
                    var interning = ((NoiseRouterCapabilities) (Object) state).auram$routerInterning();
                    if (interning == null || interning.sourceCount() == 0) {
                        throw new AssertionError("Router interning did not cover the full graph");
                    }
                    routerSources += interning.sourceCount();
                }
                Random positions = new Random(seed ^ 0x5DEECE66DL);
                int previousX = 0, previousZ = 0;
                for (int i = 0; i < POSITIONS; i++) {
                    // Mix far jumps with moves inside the same chunk and to a neighbouring cell.
                    int x, z;
                    switch (i % 4) {
                        case 0 -> { x = positions.nextInt(200_000) - 100_000; z = positions.nextInt(200_000) - 100_000; }
                        case 1 -> { x = previousX + 4; z = previousZ; }
                        case 2 -> { x = previousX - 17; z = previousZ + 33; }
                        default -> { x = positions.nextInt(4096) - 2048; z = positions.nextInt(4096) - 2048; }
                    }
                    previousX = x;
                    previousZ = z;
                    int top = i % 3 == 0 ? Integer.MAX_VALUE : 40 + positions.nextInt(200);
                    int bottom = i % 5 == 0 ? 30 : Integer.MIN_VALUE;
                    Sample fresh, pooled;
                    WorldgenToggles.reuseTerrainNoise = false;
                    if (compareRouter) WorldgenToggles.reuseRouterWrappers = false;
                    fresh = sample(generator, level, state, x, z, bottom, top, noiseField, null);
                    WorldgenToggles.reuseTerrainNoise = true;
                    if (compareRouter) WorldgenToggles.reuseRouterWrappers = true;
                    // Leave an idle sampler from a distant origin, then take it for this cell.
                    NoiseChunk expectedSampler;
                    try (TerrainCell warm = TerrainCell.open(generator, x + 70_001, z - 9_999, level, state, bottom, top)) {
                        expectedSampler = (NoiseChunk) noiseField.get(warm);
                        int warmY = Math.min(top, level.getMaxBuildHeight() - 1);
                        if (bottom != Integer.MIN_VALUE) warmY = Math.max(warmY, bottom);
                        warm.state(x + 70_001, warmY, z - 9_999);
                    }
                    pooled = sample(generator, level, state, x, z, bottom, top, noiseField, expectedSampler);
                    reused++;
                    if (fresh.lowY != pooled.lowY || fresh.highY != pooled.highY) {
                        throw new AssertionError("Prepared range changed at " + x + "," + z);
                    }
                    for (int k = 0; k < fresh.states.length; k++) {
                        if (fresh.states[k] != pooled.states[k]) {
                            throw new AssertionError("State mismatch seed=" + seed + " x=" + x + " z=" + z + " index=" + k
                                    + " fresh=" + fresh.states[k] + " pooled=" + pooled.states[k]);
                        }
                        if (fresh.flags[k] != pooled.flags[k]) {
                            throw new AssertionError("Fluid update flag mismatch seed=" + seed + " x=" + x + " z=" + z + " index=" + k);
                        }
                    }
                    for (int k = 0; k < fresh.heights.length; k++) {
                        if (fresh.heights[k] != pooled.heights[k]) throw new AssertionError("Height mismatch at " + x + "," + z);
                        if (fresh.surfaces[k] != pooled.surfaces[k]) throw new AssertionError("Preliminary surface mismatch at " + x + "," + z);
                    }
                    states += fresh.states.length;
                    flags += fresh.flags.length;
                    heights += fresh.heights.length;
                    surfaces += fresh.surfaces.length;
                    if (fresh.highY < level.getMaxBuildHeight() - 1) bounded++;
                }
            }
        } finally {
            WorldgenToggles.reuseTerrainNoise = before;
            WorldgenToggles.reuseRouterWrappers = routerBefore;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("seeds", 3);
        result.put("positions_per_seed", POSITIONS);
        result.put("equivalent_block_states", states);
        result.put("equivalent_fluid_update_flags", flags);
        result.put("equivalent_heights", heights);
        result.put("equivalent_preliminary_surfaces", surfaces);
        result.put("bounded_cells", bounded);
        result.put("reused_samplers", reused);
        result.put("interned_router_sources", routerSources);
        Files.writeString(Path.of("terrain-reuse.json"), new GsonBuilder().setPrettyPrinting().create().toJson(result) + "\n");
    }

    private static Sample sample(NoiseBasedChunkGenerator generator, ServerLevel level, RandomState state,
                                 int x, int z, int bottom, int top, Field noiseField, NoiseChunk expectedSampler)
            throws Exception {
        try (TerrainCell cell = TerrainCell.open(generator, x, z, level, state, bottom, top)) {
            if (cell == null) throw new AssertionError("Fixture did not supply complete interpolation cells");
            NoiseChunk noise = (NoiseChunk) noiseField.get(cell);
            if (expectedSampler != null && noise != expectedSampler) {
                throw new AssertionError("Expected to reuse the sampler from the distant origin at " + x + "," + z);
            }
            int originX = Math.floorDiv(x, cell.width()) * cell.width();
            int originZ = Math.floorDiv(z, cell.width()) * cell.width();
            int lowY = Math.max(cell.minY(), bottom == Integer.MIN_VALUE ? cell.minY() : bottom);
            int highY = Math.min(cell.maxY() - 1, top);
            while (!cell.covers(lowY, highY)) highY--;
            int width = cell.width();
            int span = highY - lowY + 1;
            Object[] states = new Object[width * width * span];
            boolean[] flags = new boolean[states.length];
            int index = 0;
            for (int dx = 0; dx < width; dx++) for (int dz = 0; dz < width; dz++) {
                for (int y = highY; y >= lowY; y--) {
                    states[index] = cell.state(originX + dx, y, originZ + dz);
                    flags[index++] = noise.aquifer().shouldScheduleFluidUpdate();
                }
            }
            int[] heights = new int[width * width];
            int[] surfaces = new int[width * width];
            for (int dx = 0; dx < width; dx++) for (int dz = 0; dz < width; dz++) {
                int column = dx * width + dz;
                heights[column] = highY == cell.maxY() - 1 && lowY == cell.minY()
                        ? cell.height(originX + dx, originZ + dz, Heightmap.Types.OCEAN_FLOOR_WG, cell.minY()) : 0;
                surfaces[column] = noise.preliminarySurfaceLevel(originX + dx * 4, originZ + dz * 4);
            }
            return new Sample(lowY, highY, states, flags, heights, surfaces);
        }
    }

    private record Sample(int lowY, int highY, Object[] states, boolean[] flags, int[] heights, int[] surfaces) {}
}
