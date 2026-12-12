package art.arcane.auram.mixin.softimprints;

import art.arcane.auram.compat.softimprints.FromIdMethods;
import com.nine.softimprints.config.ConfigValue;
import java.lang.reflect.Method;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ConfigValue.class, remap = false)
public abstract class EnumConversionMixin {
    @Shadow @Final public Class<?> clazz;
    @Unique private static final FromIdMethods auram$fromId = new FromIdMethods();

    // The target has already checked for an enum and a String. Invoking here keeps
    // ConfigValue as the reflection caller and retains its enclosing fallback handler.
    @Inject(method = "cast", at = @At(value = "CONSTANT", args = "stringValue=fromId"), cancellable = true)
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void auram$convertEnum(Object value, CallbackInfoReturnable<Object> cir) throws ReflectiveOperationException {
        Method method = auram$fromId.get(clazz);
        cir.setReturnValue(method == null
                ? Enum.valueOf((Class) clazz, (String) value)
                : method.invoke(null, value));
    }
}
