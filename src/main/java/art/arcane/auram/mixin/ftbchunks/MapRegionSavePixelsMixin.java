package art.arcane.auram.mixin.ftbchunks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ftb.mods.ftbchunks.client.map.MapRegionData;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MapRegionData.class, remap = false)
abstract class MapRegionSavePixelsMixin {
    @WrapOperation(method = "write()V", at = @At(value = "INVOKE",
            target = "Ljava/awt/image/BufferedImage;setRGB(III)V"), require = 5)
    private void auram$setPackedPixel(BufferedImage image, int x, int y, int rgb, Operation<Void> original) {
        int type = image.getType();
        if ((type == BufferedImage.TYPE_INT_ARGB || type == BufferedImage.TYPE_INT_RGB)
                && image.getRaster().getDataBuffer() instanceof DataBufferInt pixels) {
            // write() allocates fresh full-size images, so rows are contiguous and start at zero.
            pixels.getData()[y * image.getWidth() + x] = type == BufferedImage.TYPE_INT_RGB ? rgb & 0xFFFFFF : rgb;
        } else {
            original.call(image, x, y, rgb);
        }
    }
}
