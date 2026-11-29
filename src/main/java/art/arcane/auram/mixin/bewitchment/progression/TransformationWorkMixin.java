package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.api.component.TransformationComponent", remap = false)
abstract class TransformationWorkMixin {
    @Shadow @Final private Player obj;

    @Inject(method = "setTransformation", at = @At("RETURN"))
    private void auram$transformationAcquired(CallbackInfo callback) {
        WickedProgress.transformationAcquired(obj);
    }

    @Inject(method = "setAlternateForm", at = @At("RETURN"))
    private void auram$changedForm(boolean alternate, CallbackInfo callback) {
        if (alternate) WickedProgress.transformed(obj);
    }
}
