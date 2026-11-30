package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.prediction.Predictions;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = Predictions.class, remap = false)
abstract class PredictionWorkMixin {
    @Inject(method = "read", at = @At("TAIL"))
    private static void auram$recordPrediction(ServerPlayer subject, ServerPlayer reader, CallbackInfo ci) {
        WitcheryProgress.readPrediction(reader);
    }
}
