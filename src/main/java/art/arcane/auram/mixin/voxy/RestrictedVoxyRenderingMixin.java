package art.arcane.auram.mixin.voxy;

import art.arcane.auram.map.DimensionMapPolicy;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.config.VoxyConfig", remap = false)
abstract class RestrictedVoxyRenderingMixin {
    @Inject(method = "isRenderingBlacklisted", at = @At("HEAD"), cancellable = true)
    private void auram$hideRestrictedLods(ResourceLocation dimension, CallbackInfoReturnable<Boolean> ci) {
        if (DimensionMapPolicy.blocked(dimension)) ci.setReturnValue(true);
    }
}
