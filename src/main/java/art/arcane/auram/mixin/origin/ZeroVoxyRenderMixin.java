package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.config.VoxyConfig", remap = false)
abstract class ZeroVoxyRenderMixin {
    @Inject(method = "isRenderingEnabled(Lnet/minecraft/resources/ResourceLocation;)Z", at = @At("HEAD"), cancellable = true)
    private void auram$disableZeroVoxyRendering(ResourceLocation dimension, CallbackInfoReturnable<Boolean> cir) {
        if (ZeroDimension.ID.equals(dimension)) cir.setReturnValue(false);
    }
}
