package art.arcane.auram.mixin.tweak;

import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.github.minecraftschurlimods.arsmagicalegacy.compat.CompatManager", remap = false)
abstract class ArsLegacyOptionalProbeMixin {
    @Inject(method = "lambda$getClasses$1", at = @At("HEAD"), cancellable = true)
    private static void auram$skipMissingProbe(Class<?> handler, String candidate, CallbackInfoReturnable<Class<?>> result) {
        if (candidate.equals("com.github.minecraftschurlimods.arsmagicalegacy.compat.theoneprobe.TOPCompat")
                && !ModList.get().isLoaded("theoneprobe")) {
            result.setReturnValue(null);
        }
    }
}
