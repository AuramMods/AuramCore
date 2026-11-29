package art.arcane.auram.mixin.mekanism;

import net.irisshaders.iris.api.v0.IrisApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "mekanism.client.render.tileentity.RenderEnergyCube", remap = false)
abstract class EnergyCubeShadowMixin {
    @Inject(method = "render(Lmekanism/common/tile/TileEntityEnergyCube;FLcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("HEAD"), cancellable = true)
    private void auram$skipDeferredCoreInShadowPass(CallbackInfo ci) {
        // The core uses Mekanism's deferred world buffer, which does not belong to Iris's shadow pass.
        if (IrisApi.getInstance().isRenderingShadowPass()) {
            ci.cancel();
        }
    }
}
