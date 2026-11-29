package art.arcane.auram.mixin.adapt;

import art.arcane.auram.client.adapt.AdaptBookViewport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(targets = "art.arcane.adapt.client.theme.BandStage", remap = false)
abstract class AdaptBookBandMixin {
    @ModifyConstant(method = "clear", constant = @Constant(intValue = 1), require = 4, allow = 4,
            slice = @Slice(to = @At(value = "INVOKE", target = "Lart/arcane/adapt/client/theme/BookGeometry;keep()Ljava/util/List;")))
    private static int auram$letBandCrossPlateEdge(int inset) {
        return AdaptBookViewport.decorationInset(inset);
    }
}
