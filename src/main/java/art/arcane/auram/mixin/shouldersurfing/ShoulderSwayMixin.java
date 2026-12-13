package art.arcane.auram.mixin.shouldersurfing;

import com.github.exopandora.shouldersurfing.api.client.Perspective;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "mirsario.cameraoverhaul.CameraSystem", remap = false)
abstract class ShoulderSwayMixin {
    @ModifyExpressionValue(method = "noiseOffset", at = @At(value = "FIELD",
            target = "Lmirsario/cameraoverhaul/configuration/ConfigData$General;cameraSwayIntensity:D"), require = 1)
    private double auram$steadyShoulderView(double intensity) {
        return Perspective.current() == Perspective.SHOULDER_SURFING ? 0.0 : intensity;
    }
}
