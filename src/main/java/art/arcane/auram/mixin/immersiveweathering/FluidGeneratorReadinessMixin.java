package art.arcane.auram.mixin.immersiveweathering;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.ordana.immersive_weathering.data.fluid_generators.FluidGeneratorsHandler", remap = false)
abstract class FluidGeneratorReadinessMixin {
    @WrapOperation(method = "generate", at = @At(value = "INVOKE", target =
            "Lnet/mehvahdjukaar/moonlight/api/platform/PlatHelper;isAreaLoaded(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;I)Z"))
    private static boolean auram$requireReadyFluidArea(LevelReader level, BlockPos pos, int radius, Operation<Boolean> original) {
        if (!original.call(level, pos, radius)) return false;
        if (!(level instanceof ServerLevel server)) return true;

        // The existing area check can see a FULL ticket before its chunk is ready.
        var chunks = server.getChunkSource();
        for (int x = (pos.getX() - radius) >> 4; x <= (pos.getX() + radius) >> 4; x++) {
            for (int z = (pos.getZ() - radius) >> 4; z <= (pos.getZ() + radius) >> 4; z++) {
                if (chunks.getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }
}
