package art.arcane.auram.mixin.create.progression;

import art.arcane.auram.compat.create.progression.CreationistProgress;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KineticBlockEntity.class, remap = false)
abstract class DriveWorkMixin {
    @Inject(method = "onSpeedChanged", at = @At("TAIL"))
    private void auram$driveRuns(float previous, CallbackInfo ci) {
        var drive = (KineticBlockEntity) (Object) this;
        if (previous == 0 && drive.getSpeed() != 0) CreationistProgress.driveActivated(drive);
    }
}
