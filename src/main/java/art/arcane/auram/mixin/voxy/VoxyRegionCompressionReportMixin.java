package art.arcane.auram.mixin.voxy;

import art.arcane.auram.storage.RegionCompression;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Pseudo
@Mixin(targets = "me.cortex.voxy.server.DistantGenerationReport", remap = false)
abstract class VoxyRegionCompressionReportMixin {
    @Inject(method = "format", at = @At("RETURN"), cancellable = true)
    private void auram$appendCompression(long elapsedNanos, Map<?, ?> coverage, boolean pending,
                                         CallbackInfoReturnable<String> result) {
        result.setReturnValue(RegionCompression.decorateVoxyReport(result.getReturnValue(), elapsedNanos));
    }
}
