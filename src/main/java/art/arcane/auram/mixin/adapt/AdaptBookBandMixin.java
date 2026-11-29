package art.arcane.auram.mixin.adapt;

import art.arcane.auram.client.adapt.AdaptBookViewport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = "art.arcane.adapt.client.theme.BandStage", remap = false)
abstract class AdaptBookBandMixin {
    @ModifyConstant(method = "clear", constant = @Constant(intValue = 1), require = 4)
    private static int auram$letBandCrossPlateEdge(int inset) {
        return AdaptBookViewport.decorationInset(inset);
    }
}
