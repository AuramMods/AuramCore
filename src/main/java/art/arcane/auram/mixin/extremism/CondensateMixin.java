package art.arcane.auram.mixin.extremism;

import it.zerono.mods.extremereactors.api.IMapping;
import it.zerono.mods.extremereactors.api.coolant.Coolant;
import it.zerono.mods.extremereactors.api.coolant.Vapor;
import it.zerono.mods.extremereactors.gamecontent.multiblock.common.FluidContainer;
import it.zerono.mods.extremereactors.gamecontent.multiblock.common.FluidType;
import it.zerono.mods.extremereactors.gamecontent.multiblock.common.variant.IMultiblockFluidGeneratorVariant;
import it.zerono.mods.zerocore.lib.data.stack.OperationMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FluidContainer.class, remap = false)
public abstract class CondensateMixin {
    @Shadow public abstract int getGasAmount();
    @Shadow protected abstract IMapping<Vapor, Coolant> getCurrentCondensation();
    @Shadow public abstract int condensate(int vaporUsed, IMapping<Vapor, Coolant> condensation);

    @Inject(method = "onCondensation", at = @At("HEAD"), cancellable = true)
    private void auram$condenseLastBatch(int requested, boolean ventAll, IMultiblockFluidGeneratorVariant variant,
                                         CallbackInfoReturnable<Integer> callback) {
        int available = getGasAmount();
        if (ventAll || available <= 0 || requested < available) return;
        var mapping = getCurrentCondensation();
        // Draining the final batch clears the vapor identity before the original lookup.
        var tank = (FluidContainer) (Object) this;
        int consumed = tank.extract(FluidType.Gas, available, OperationMode.Execute).getAmount();
        callback.setReturnValue(condensate(consumed, mapping));
    }
}
