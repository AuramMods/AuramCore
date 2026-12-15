package art.arcane.auram.mixin.roadarchitect;

import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChunkMap.class)
public interface VisibleChunks {
    @Invoker("getVisibleChunkIfPresent") ChunkHolder auram$visibleChunk(long position);
}
