package art.arcane.auram.mixin.itemparticles;

import art.arcane.auram.client.particles.ItemBatchCompletion;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.lopymine.itp.family.generation.batch.BatchResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.lopymine.itp.family.generation.batch.ItemRenderBatcher", remap = false)
abstract class ItemBatcherMixin {
    @Inject(method = "awaitAngGet", at = @At("HEAD"), cancellable = true)
    private static void auram$waitForProducer(BatchResult<?> result, String description, CallbackInfoReturnable<Object> cir) {
        try {
            if (result.isReady() || (!RenderSystem.isOnRenderThread() && ((ItemBatchCompletion) result).auram$await())) {
                cir.setReturnValue(result.getValue());
                return;
            }
            LogUtils.getLogger().warn("Item Particles received no render result for {}", description);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        cir.setReturnValue(null);
    }
}
