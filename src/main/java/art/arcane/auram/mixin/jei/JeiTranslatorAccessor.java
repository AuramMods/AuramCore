package art.arcane.auram.mixin.jei;

import mezz.jei.common.util.Translator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Locale;
import java.util.function.Supplier;

@Pseudo
@Mixin(value = Translator.class, remap = false)
public interface JeiTranslatorAccessor {
    @Accessor("localeSupplier")
    static Supplier<Locale> auram$localeSupplier() {
        throw new AssertionError();
    }
}
