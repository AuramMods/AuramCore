package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.engine.xp.Curves;
import art.arcane.adapt.engine.xp.NewtonCurve;
import art.arcane.auram.compat.adapt.AuramXpCurve;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Arrays;

@Mixin(value = Curves.class, remap = false)
abstract class AdaptXpCurveMixin {
    @Invoker("<init>")
    private static Curves auram$createPreset(String name, int ordinal, NewtonCurve curve) {
        throw new AssertionError("Mixin did not supply the Adapt curve constructor");
    }

    @ModifyReturnValue(method = "$values", at = @At("RETURN"))
    private static Curves[] auram$appendPreset(Curves[] values) {
        Curves[] extended = Arrays.copyOf(values, values.length + 1);
        extended[values.length] = auram$createPreset("AURAM", values.length, AuramXpCurve.INSTANCE);
        return extended;
    }
}
