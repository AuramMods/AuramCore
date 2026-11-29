package art.arcane.auram.mixin.drugs;

import art.arcane.auram.compat.drugs.DrugsProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import ivorius.psychedelicraft.block.entity.MashTubBlockEntity;
import ivorius.psychedelicraft.fluid.ProcessingTank;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MashTubBlockEntity.class)
abstract class MashOutputMixin {
    @WrapOperation(method = "tickProcessing", remap = false, at = @At(value = "INVOKE",
            target = "Livorius/psychedelicraft/fluid/ProcessingTank;replace(Lnet/minecraftforge/fluids/FluidStack;)V", remap = false))
    private void auram$finishedMash(ProcessingTank tank, FluidStack finished, Operation<Void> original) {
        original.call(tank, finished);
        DrugsProgress.mash((MashTubBlockEntity) (Object) this, finished);
    }
}
