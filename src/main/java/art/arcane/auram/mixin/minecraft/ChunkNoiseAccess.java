package art.arcane.auram.mixin.minecraft;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChunkAccess.class)
public interface ChunkNoiseAccess {
    @Accessor("noiseChunk") NoiseChunk auram$noiseChunk();
    @Accessor("noiseChunk") void auram$setNoiseChunk(NoiseChunk noise);
}
