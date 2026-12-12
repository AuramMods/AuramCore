package art.arcane.auram.mixin.dsurround;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "org.orecruncher.dsurround.runtime.audio.SoundFXProcessor", remap = false)
abstract class SoundDiagnosticsMixin {
    @Unique private static volatile int auram$tickedSources = -1;

    @Redirect(method = "processSounds", at = @At(value = "INVOKE",
            target = "Ljava/lang/String;formatted([Ljava/lang/Object;)Ljava/lang/String;"))
    private static String auram$publishCount(String format, Object[] args) {
        auram$tickedSources = (int) args[0];
        return "";
    }

    @Redirect(method = "onGatherText", at = @At(value = "FIELD",
            target = "Lorg/orecruncher/dsurround/runtime/audio/SoundFXProcessor;diagnosticString:Ljava/lang/String;"))
    private static String auram$describeCount() {
        int count = auram$tickedSources;
        return count < 0 ? "" : "(ticked: %d)".formatted(count);
    }
}
