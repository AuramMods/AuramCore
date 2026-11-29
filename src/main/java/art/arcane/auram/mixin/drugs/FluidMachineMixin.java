package art.arcane.auram.mixin.drugs;

import art.arcane.auram.compat.drugs.DrugsProgress;
import ivorius.psychedelicraft.block.entity.FluidMachineBlockEntity;
import ivorius.psychedelicraft.block.entity.FluidProcessingBlockEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FluidMachineBlockEntity.class)
abstract class FluidMachineMixin {
    @Inject(method = "transferHeldFluid", at = @At("RETURN"), remap = false)
    private void auram$manualIntake(Player actor, InteractionHand hand, int amount, boolean drain,
                                    CallbackInfoReturnable<Boolean> cir) {
        if (!drain && cir.getReturnValueZ() && (Object) this instanceof FluidProcessingBlockEntity machine)
            DrugsProgress.operator(machine, actor);
    }

    @Inject(method = "transfer", at = @At("RETURN"), remap = false)
    private void auram$vesselIntake(int slot, CallbackInfoReturnable<Boolean> cir) {
        if (slot == FluidMachineBlockEntity.INPUT && cir.getReturnValueZ()
                && (Object) this instanceof FluidProcessingBlockEntity machine) {
            DrugsProgress.operator(machine, DrugsProgress.menuInput(machine));
        }
    }

    @Inject(method = "startTransfer", at = @At("HEAD"), remap = false)
    private void auram$invalidateReplacedVessel(int slot, CallbackInfo ci) {
        if (slot == FluidMachineBlockEntity.INPUT)
            DrugsProgress.menuInput((FluidMachineBlockEntity) (Object) this, null);
    }
}
