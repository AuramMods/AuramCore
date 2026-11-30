package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.insight.InsightFocus;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = InsightFocus.class, remap = false)
abstract class InsightFocusMixin {
    @ModifyConstant(method = "advance", constant = @Constant(doubleValue = 140.0D))
    private double auram$changeFocusTiming(double duration, @Local(argsOnly = true) boolean focused) {
        return focused ? 65D : 155D;
    }
}
