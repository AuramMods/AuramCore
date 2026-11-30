package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.content.adaptation.discovery.InsightLens;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = InsightLens.class, remap = false)
abstract class InsightLensMixin {
    @ModifyConstant(method = "lookTarget", constant = @Constant(doubleValue = 0.3D))
    private static double auram$inspectOnlyDirectHits(double padding) {
        return 0D;
    }
}
