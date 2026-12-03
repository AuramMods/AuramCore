package art.arcane.auram.mixin.minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.world.level.levelgen.NoiseChunk$CacheOnce")
public interface NoiseCacheOnceAccess {
    @Accessor("lastCounter") void auram$setLastCounter(long counter);
    @Accessor("lastArrayCounter") void auram$setLastArrayCounter(long counter);
    @Accessor("lastArray") void auram$setLastArray(double[] values);
}
