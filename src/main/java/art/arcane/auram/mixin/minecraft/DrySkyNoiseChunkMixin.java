package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.DrySkyAquifer;
import art.arcane.auram.util.DrySkyProbe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(NoiseChunk.class)
abstract class DrySkyNoiseChunkMixin {
    @Redirect(method = {"m_209215_", "lambda$new$0(Lnet/minecraft/world/level/levelgen/DensityFunction;"
            + "Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;)Lnet/minecraft/world/level/block/state/BlockState;"},
            at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/levelgen/Aquifer;computeSubstance(Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;D)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState auram$skipDryAquiferSearch(Aquifer aquifer, DensityFunction.FunctionContext context, double density) {
        if (density <= 0 && aquifer instanceof DrySkyAquifer sky) {
            if (DrySkyProbe.ENABLED) DrySkyProbe.ELIGIBLE.increment();
            if (sky.auram$skipDrySky(context.blockX(), context.blockY(), context.blockZ())) {
                if (DrySkyProbe.ENABLED) DrySkyProbe.SKIPPED.increment();
                if (DrySkyProbe.VERIFY) {
                    BlockState original = aquifer.computeSubstance(context, density);
                    boolean originalFlag = aquifer.shouldScheduleFluidUpdate();
                    if (!sky.auram$skipDrySky(context.blockX(), context.blockY(), context.blockZ())
                            || original != Blocks.AIR.defaultBlockState()
                            || aquifer.shouldScheduleFluidUpdate() != originalFlag) {
                        throw new IllegalStateException("Dry-sky aquifer disagrees at " + context.blockX()
                                + "," + context.blockY() + "," + context.blockZ());
                    }
                    DrySkyProbe.VERIFIED.increment();
                }
                return Blocks.AIR.defaultBlockState();
            }
            if (DrySkyProbe.ENABLED) DrySkyProbe.FALLBACK.increment();
        }
        return aquifer.computeSubstance(context, density);
    }
}
