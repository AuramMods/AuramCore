package art.arcane.auram.mixin.clientmodel;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.mehvahdjukaar.moonlight.api.resources.textures.Palette;
import net.mehvahdjukaar.moonlight.api.resources.textures.TextureImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.mehvahdjukaar.amendments.client.ClientResourceGenerator", remap = false)
abstract class AnimatedRecordPaletteMixin {
    @WrapOperation(method = "lambda$generateJukeboxAssets$7", at = @At(value = "INVOKE",
            target = "Lnet/mehvahdjukaar/moonlight/api/resources/textures/Palette;fromImage(Lnet/mehvahdjukaar/moonlight/api/resources/textures/TextureImage;Lnet/mehvahdjukaar/moonlight/api/resources/textures/TextureImage;)Lnet/mehvahdjukaar/moonlight/api/resources/textures/Palette;"))
    private Palette auram$sampleRecordFirstFrame(TextureImage record, TextureImage mask, Operation<Palette> original) {
        if (mask == null || mask.frameCount() != 1 || record.imageWidth() != mask.frameWidth()
                || record.imageHeight() <= mask.frameHeight() || record.imageHeight() % mask.frameHeight() != 0) {
            return original.call(record, mask);
        }

        // The static jukebox skin uses the first frame of each vertical strip.
        // The original texture and its animation remain available to Amendments' compositor.
        try (var firstFrame = TextureImage.createNew(mask.frameWidth(), mask.frameHeight())) {
            for (int y = 0; y < mask.frameHeight(); y++) {
                for (int x = 0; x < mask.frameWidth(); x++) {
                    firstFrame.setPixel(x, y, record.getPixel(x, y));
                }
            }
            return original.call(firstFrame, mask);
        }
    }
}
