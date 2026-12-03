package art.arcane.auram.mixin.minecraft;

import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.world.level.levelgen.NoiseChunk$FlatCache")
public interface NoiseFlatCacheAccess {
    @Accessor("values") double[][] auram$values();
    @Accessor("noiseFiller") DensityFunction auram$noiseFiller();
}
