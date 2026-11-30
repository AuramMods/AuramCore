package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.blocks.tiles.BlockEntityFlowerGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BlockEntityFlowerGenerator.class, remap = false)
abstract class FlowerGenerationMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target =
            "Lde/ellpeck/naturesaura/blocks/tiles/BlockEntityFlowerGenerator;generateAura(I)V"))
    private void auram$createdAura(BlockEntityFlowerGenerator generator, int units, Operation<Void> original) {
        original.call(generator, units);
        if (units > 0) NaturistProgress.work(NaturistProgress.owner(generator),
                "generation/flowers", 12, "generation", 1, 16);
    }
}
