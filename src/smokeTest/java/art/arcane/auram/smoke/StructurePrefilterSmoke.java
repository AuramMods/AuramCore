package art.arcane.auram.smoke;

import art.arcane.auram.util.TerrainBatch;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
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
    }

    private static Structure.GenerationContext context(ServerLevel level, ChunkAccess chunk, Predicate<Holder<Biome>> valid) {
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        return new Structure.GenerationContext(level.registryAccess(), generator, generator.getBiomeSource(), source.randomState(),
                level.getStructureManager(), level.getSeed(), chunk.getPos(), chunk, valid);
    }
}
