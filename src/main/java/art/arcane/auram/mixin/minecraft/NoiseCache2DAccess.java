package art.arcane.auram.mixin.minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.world.level.levelgen.NoiseChunk$Cache2D")
public interface NoiseCache2DAccess {
    @Accessor("lastPos2D")
    void auram$setLastPos2D(long position);
}
