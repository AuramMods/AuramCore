package art.arcane.auram.mixin.sable;

import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.physics.impl.rapier.RapierPhysicsPipeline", remap = false)
abstract class ContraptionPosesMixin {
    @Shadow @Final private Object2ObjectMap<?, ?> activeContraptions;

    @Inject(method = "updateContraptionPoses", at = @At("HEAD"), cancellable = true)
    private void auram$skipEmptyPoseUpdates(CallbackInfo ci) {
        if (activeContraptions.isEmpty()) ci.cancel();
    }
}
