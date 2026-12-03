package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.ParallelWorldgenWork;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Environmental and Biomes We've Gone keep per-build scratch state and an unsynchronized cache on
 * SurfaceSystem. With surface and carvers running in parallel, each thread builds its own surface
 * system from the same inputs. Its noises and bands are derived only from those inputs.
 */
@Mixin(RandomState.class)
public abstract class ThreadSurfaceSystemMixin {
    @Unique private ThreadLocal<SurfaceSystem> auram$threadSurfaces;

    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "net/minecraft/world/level/levelgen/SurfaceSystem"))
    private SurfaceSystem auram$recordSurfaceInputs(RandomState random, BlockState defaultBlock, int seaLevel,
                                                    PositionalRandomFactory noiseRandom, Operation<SurfaceSystem> original) {
        SurfaceSystem shared = original.call(random, defaultBlock, seaLevel, noiseRandom);
        auram$threadSurfaces = ThreadLocal.withInitial(() -> original.call(random, defaultBlock, seaLevel, noiseRandom));
        return shared;
    }

    @ModifyReturnValue(method = "surfaceSystem", at = @At("RETURN"))
    private SurfaceSystem auram$threadSurface(SurfaceSystem shared) {
        return ParallelWorldgenWork.isActive() && auram$threadSurfaces != null ? auram$threadSurfaces.get() : shared;
    }
}
