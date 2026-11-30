package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistAdaptations;
import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.blocks.tiles.BlockEntityRFConverter;
import net.minecraftforge.energy.IEnergyStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockEntityRFConverter.class)
abstract class AuraForgeMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;ceil(D)I"))
    private int auram$conversionDebit(int amount) {
        return NaturistAdaptations.cost((BlockEntityRFConverter) (Object) this, NaturistAdaptations.Perk.CURRENT, amount);
    }

    @WrapOperation(method = "tick", remap = false, at = @At(value = "INVOKE", ordinal = 1, remap = false,
            target = "Lnet/minecraftforge/energy/IEnergyStorage;receiveEnergy(IZ)I"))
    private int auram$deliveredEnergy(IEnergyStorage receiver, int amount, boolean simulate, Operation<Integer> original) {
        int accepted = original.call(receiver, amount, simulate);
        if (!simulate && accepted > 0) NaturistProgress.work(NaturistProgress.owner((BlockEntityRFConverter) (Object) this),
                "devices/fe_output", 16, "energy", 1, 15);
        return accepted;
    }
}
