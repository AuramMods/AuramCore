package art.arcane.auram.mixin.minecraft;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.OreVeinifier;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(OreVeinifier.class)
public interface OreVeinifierAccess {
    @Invoker("create")
    static NoiseChunk.BlockStateFiller auram$create(DensityFunction toggle, DensityFunction ridged,
            DensityFunction gap, PositionalRandomFactory random) {
        throw new AssertionError();
    }
}
