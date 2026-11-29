package art.arcane.auram.mixin.drugs;

import art.arcane.auram.compat.drugs.DrugsProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import ivorius.psychedelicraft.block.entity.FluidProcessingBlockEntity;
import ivorius.psychedelicraft.fluid.BrewProcess;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FluidProcessingBlockEntity.class)
abstract class FluidProcessingMixin {
    @Unique private int auram$observedAmount;

    @Inject(method = "load", at = @At("RETURN"))
    private void auram$restoreAmount(CompoundTag tag, CallbackInfo ci) {
        auram$observedAmount = ((FluidProcessingBlockEntity) (Object) this).getTank().getFluidAmount();
    }

    @Inject(method = "onTankContentsChanged", at = @At("HEAD"), remap = false)
    private void auram$disownAnonymousBatch(CallbackInfo ci) {
        var machine = (FluidProcessingBlockEntity) (Object) this;
        int amount = machine.getTank().getFluidAmount();
        if (amount == 0 || amount > auram$observedAmount) DrugsProgress.operator(machine, null);
        auram$observedAmount = amount;
    }

    @WrapMethod(method = "processFluid(Livorius/psychedelicraft/fluid/BrewProcess;IZ)V", remap = false)
    private void auram$rankedStages(BrewProcess stage, int ticks, boolean ready, Operation<Void> original) {
        var machine = (FluidProcessingBlockEntity) (Object) this;
        original.call(stage, DrugsProgress.duration(machine, stage, ticks), ready);
    }

    @WrapMethod(method = "completeProcess", remap = false)
    private boolean auram$finishedStage(BrewProcess stage, FluidStack fluid, Operation<Boolean> original) {
        var machine = (FluidProcessingBlockEntity) (Object) this;
        var operator = DrugsProgress.operator(machine);
        boolean success = original.call(stage, fluid);
        if (success && operator != null) DrugsProgress.processed(operator, stage, fluid);
        return success;
    }
}
