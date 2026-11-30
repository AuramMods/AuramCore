package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.DrySkyCells;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(NoiseBasedChunkGenerator.class)
abstract class DrySkyGeneratorCellsMixin {
    private static final String SELECT_CELL = "Lnet/minecraft/world/level/levelgen/NoiseChunk;selectCellYZ(II)V";

    @WrapOperation(method = "doFill", at = @At(value = "INVOKE", target = SELECT_CELL))
    private void auram$chooseNoiseCell(NoiseChunk noise, int y, int z, Operation<Void> original,
                                       @Share("auram$emptyNoiseCell") LocalBooleanRef empty) {
        boolean skip = ((DrySkyCells) noise).auram$skipDryCell(y, z);
        empty.set(skip);
        if (!skip) original.call(noise, y, z);
    }

    @ModifyVariable(method = "doFill", index = 24, at = @At("STORE"), slice = @Slice(
            from = @At(value = "INVOKE", target = SELECT_CELL),
            to = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/NoiseChunk;updateForY(ID)V")))
    private int auram$skipEmptyNoiseLoop(int initialCellY, @Share("auram$emptyNoiseCell") LocalBooleanRef empty) {
        return empty.get() ? -1 : initialCellY;
    }
}
