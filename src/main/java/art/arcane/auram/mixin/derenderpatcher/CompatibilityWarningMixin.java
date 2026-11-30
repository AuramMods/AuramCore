package art.arcane.auram.mixin.derenderpatcher;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.derenderpatcher.ClientCompatibilityWarning", remap = false)
abstract class CompatibilityWarningMixin {
    @Redirect(method = "onPlayerLogin", at = @At(value = "INVOKE",
            target = "Lcom/derenderpatcher/compat/CompatMods;isUnsupportedFabricRenderStackLoaded()Z"))
    private static boolean auram$skipCompatibilityWarning() {
        // Keep the compatibility check in the actual render paths.
        return false;
    }
}
