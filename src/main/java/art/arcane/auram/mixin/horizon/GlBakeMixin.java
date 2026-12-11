package art.arcane.auram.mixin.horizon;

import art.arcane.auram.client.horizon.ImpostorReadbacks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "fr.clixmods.livinghorizon.render.impostor.GlBake", remap = false)
abstract class GlBakeMixin {
    @WrapOperation(method = "resume", at = @At(value = "INVOKE",
            target = "Lfr/clixmods/livinghorizon/render/impostor/GlBake;download(Lcom/mojang/blaze3d/pipeline/RenderTarget;I)[I"))
    private int[] auram$stageColor(RenderTarget target, int side, Operation<int[]> immediate) {
        int[] pixels = ImpostorReadbacks.stage(target, side);
        return pixels != null ? pixels : immediate.call(target, side);
    }

    @WrapOperation(method = "resume", at = @At(value = "INVOKE",
            target = "Lfr/clixmods/livinghorizon/render/impostor/BakeBackend$ReadBack;done([[I[[FLjava/lang/Throwable;)V"))
    private void auram$publishReady(@Coerce Object receiver, int[][] pictures, float[][] depths,
                                    Throwable failure, Operation<Void> publish) {
        ImpostorReadbacks.whenReady(pictures, () -> publish.call(receiver, pictures, depths, failure));
    }
}
