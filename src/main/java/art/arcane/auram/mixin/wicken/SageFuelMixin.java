package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenAdaptations;
import art.arcane.auram.compat.wicken.WickenWorkstation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.joefoxe.hexerei.tileentity.SageBurningPlateTile;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SageBurningPlateTile.class, remap = false)
abstract class SageFuelMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "FIELD",
            target = "Lnet/joefoxe/hexerei/tileentity/SageBurningPlateTile;burnTimeMax:I"))
    private int wicken$burnTime(int ticks) {
        var station = (SageBurningPlateTile) (Object) this;
        var player = WickenWorkstation.igniter(station);
        int benefit = WickenAdaptations.benefit(player, WickenAdaptations.Perk.SAGE);
        return ticks + (int) ((ticks + 1L) * benefit / 100);
    }

    @Inject(method = "removeItem", remap = true, at = @At("RETURN"))
    private void wicken$removedFuel(int slot, int count, CallbackInfoReturnable<ItemStack> ci) {
        if (slot == 0 && !ci.getReturnValue().isEmpty()) {
            WickenWorkstation.clear((SageBurningPlateTile) (Object) this, "sage");
        }
    }
}
