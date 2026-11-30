package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.engine.xp.Curves;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(targets = "art.arcane.adapt.shadow.gson.internal.bind.TypeAdapters$EnumTypeAdapter", remap = false)
abstract class AdaptXpCurveCodecMixin {
    @Shadow @Final private Map<String, Enum<?>> nameToConstant;
    @Shadow @Final private Map<Enum<?>, String> constantToName;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$registerXpCurveName(Class<?> enumType, CallbackInfo ci) {
        if (enumType != Curves.class) return;
        // Gson discovers constants from declared fields. AURAM is added to the enum values array.
        Curves preset = Curves.valueOf("AURAM");
        nameToConstant.put(preset.name(), preset);
        constantToName.put(preset, preset.name());
    }
}
