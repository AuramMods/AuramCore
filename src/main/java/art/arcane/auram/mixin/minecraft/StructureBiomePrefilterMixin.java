package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.TerrainBatch;
import art.arcane.auram.util.WorldgenToggles;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidStructure;
import net.minecraft.world.level.levelgen.structure.structures.IglooStructure;
import net.minecraft.world.level.levelgen.structure.structures.JungleTempleStructure;
import net.minecraft.world.level.levelgen.structure.structures.NetherFossilStructure;
import net.minecraft.world.level.levelgen.structure.structures.SwampHutStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(Structure.class)
public abstract class StructureBiomePrefilterMixin {
    @Unique private static final String AURAM_BWG_ARCH =
            "net.potionstudios.biomeswevegone.world.level.levelgen.structure.arch.ArchStructure";

    @Inject(method = "findValidGenerationPoint", at = @At("HEAD"), cancellable = true)
    private void auram$skipTerrainOutsideStructureBiomes(Structure.GenerationContext context,
            CallbackInfoReturnable<Optional<Structure.GenerationStub>> result) {
        if (!WorldgenToggles.prefilterStructureBiomes || !(context.heightAccessor() instanceof ChunkAccess chunk)
                || !chunk.getPos().equals(context.chunkPos())) return;
        Class<?> type = getClass();
        if (type != DesertPyramidStructure.class && type != IglooStructure.class && type != JungleTempleStructure.class
                && type != NetherFossilStructure.class && type != SwampHutStructure.class
                && !type.getName().equals(AURAM_BWG_ARCH)) return;
        TerrainBatch batch = TerrainBatch.current(context.chunkGenerator(), chunk, context.randomState());
        if (batch != null && !batch.intersectsBiomes(context.chunkPos(), context.validBiome())) {
            result.setReturnValue(Optional.empty());
        }
    }
}
