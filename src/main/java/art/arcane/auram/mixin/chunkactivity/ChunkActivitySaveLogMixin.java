package art.arcane.auram.mixin.chunkactivity;

import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "toni.chunkactivitytracker.data.ChunkActivityMap", remap = false)
abstract class ChunkActivitySaveLogMixin {
    @Redirect(method = "save", at = @At(value = "INVOKE", target =
            "Lorg/apache/logging/log4j/Logger;info(Ljava/lang/String;)V"))
    private void auram$debugSaveTiming(Logger logger, String message) {
        logger.debug(message);
    }
}
