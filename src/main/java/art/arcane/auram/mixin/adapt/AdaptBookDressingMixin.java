package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.theme.Dressing;
import art.arcane.auram.client.adapt.AdaptBookViewport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(value = Dressing.class, remap = false)
abstract class AdaptBookDressingMixin {
    @ModifyConstant(method = "fits", constant = @Constant(intValue = 1), require = 4, allow = 4,
            slice = @Slice(to = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;")))
    private static int auram$letDressingCrossPlateEdge(int inset) {
        return AdaptBookViewport.decorationInset(inset);
    }
}
