package art.arcane.auram.smoke;

import art.arcane.auram.util.StructureClimateColumns;
import art.arcane.auram.util.TerrainBatch;
import art.arcane.auram.util.TerraBlenderRegions;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Predicate;

final class StructurePrefilterSmoke {
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private StructurePrefilterSmoke() {}

    static void run(ServerLevel level, ChunkAccess chunk) throws Exception {
        var arch = level.registryAccess().registryOrThrow(Registries.STRUCTURE).stream()
                .filter(structure -> structure.getClass().getName().equals(
                        "net.potionstudios.biomeswevegone.world.level.levelgen.structure.arch.ArchStructure"))
                .findFirst().orElseThrow(() -> new AssertionError("Fixture requires a registered BWG Arch"));
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        var random = source.randomState();
        var reference = arch.findValidGenerationPoint(context(level, chunk, biome -> true)).orElseThrow();
        var candidate = TerrainBatch.scoped(generator, chunk, random, false,
                () -> arch.findValidGenerationPoint(context(level, chunk, biome -> true))).orElseThrow();
        if (!reference.position().equals(candidate.position())) {
            throw new AssertionError("Arch generation point changed: " + reference.position() + " vs " + candidate.position());
        }

        boolean[] checked = {false};
        var rejected = TerrainBatch.scoped(generator, chunk, random, false,
                () -> arch.findValidGenerationPoint(context(level, chunk, biome -> {
                    if (WALKER.getCallerClass() != TerrainBatch.class) {
                        throw new AssertionError("Arch reached the post-terrain biome check");
                    }
                    checked[0] = true;
                    return false;
                })));
        if (!checked[0] || rejected.isPresent()) throw new AssertionError("Arch did not take the early reject path");
        Files.writeString(Path.of("auram-arch-prefilter-pass.txt"),
                "PASS BWG Arch matched the unfiltered start and rejected a disjoint biome predicate before probing terrain\n");
        checkClimateColumns(level, chunk.getPos());
    }

    private static void checkClimateColumns(ServerLevel level, ChunkPos first) throws Exception {
        var source = level.getChunkSource();
        var random = source.randomState();
        var original = random.sampler();
        var biomes = source.getGenerator().getBiomeSource();
        int minY = QuartPos.fromBlock(level.getMinBuildHeight() - 1);
        int maxY = QuartPos.fromBlock(level.getMaxBuildHeight() - 1);
        boolean checkDepth = Boolean.getBoolean("auram.smoke.checkStructureDepthCache");
        ChunkPos[] origins = {first, new ChunkPos(-1650, 1630), new ChunkPos(1500, 1500), new ChunkPos(-2048, -1536)};
        for (var origin : origins) {
            var cached = StructureClimateColumns.forChunk(random, origin);
            if (cached == original) throw new AssertionError("No reusable climate fields for the loaded pack");
            if (checkDepth && cached.depth() == original.depth()) {
                throw new AssertionError("No reusable depth terms for the loaded pack");
            }
            int minX = QuartPos.fromSection(origin.x);
            int minZ = QuartPos.fromSection(origin.z);
            TerraBlenderRegions.duringFill(() -> {
                for (int quartY = maxY; quartY >= minY; quartY--) {
                    for (int quartZ = minZ; quartZ < minZ + 4; quartZ++) {
                        for (int quartX = minX; quartX < minX + 4; quartX++) {
                            var point = new DensityFunction.SinglePointContext(QuartPos.toBlock(quartX),
                                    QuartPos.toBlock(quartY), QuartPos.toBlock(quartZ));
                            if (Double.doubleToRawLongBits(cached.depth().compute(point))
                                    != Double.doubleToRawLongBits(original.depth().compute(point))) {
                                throw new AssertionError("Changed depth at " + quartX + "," + quartY + "," + quartZ);
                            }
                            if (!cached.sample(quartX, quartY, quartZ).equals(original.sample(quartX, quartY, quartZ))
                                    || !biomes.getNoiseBiome(quartX, quartY, quartZ, cached)
                                    .equals(biomes.getNoiseBiome(quartX, quartY, quartZ, original))) {
                                throw new AssertionError("Changed climate or biome at " + quartX + "," + quartY + "," + quartZ);
                            }
                        }
                    }
                }
            });
        }
        int positions = origins.length * 16 * (maxY - minY + 1);
        Files.writeString(Path.of("auram-structure-climate-columns-pass.txt"),
                "PASS exact climate points and biome holders at " + positions + " quart positions\n");
    }

    private static Structure.GenerationContext context(ServerLevel level, ChunkAccess chunk, Predicate<Holder<Biome>> valid) {
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        return new Structure.GenerationContext(level.registryAccess(), generator, generator.getBiomeSource(), source.randomState(),
                level.getStructureManager(), level.getSeed(), chunk.getPos(), chunk, valid);
    }
}
