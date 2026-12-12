package art.arcane.auram.mixin.shouldersurfing;

import art.arcane.auram.compat.shouldersurfing.ExpressionPredicates;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.github.exopandora.shouldersurfing.config.Config", remap = false)
public abstract class ConfigReloadMixin {
    @Inject(method = "onConfigReload", at = @At("HEAD"))
    private static void auram$resetPredicates(CallbackInfo ci) {
        ExpressionPredicates.reload();
    }
}
