package art.arcane.auram.mixin.itemparticles;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import art.arcane.auram.client.particles.FluidRenderBatch;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import net.lopymine.itp.utils.iac.RenderedFluidImage;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.material.Fluid;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Pseudo
@Mixin(targets = "net.lopymine.itp.family.generation.ItemRendering", remap = false)
abstract class ItemRenderingMixin {
    @WrapOperation(method = {"renderItems", "renderFluidsIntoImages"}, at = @At(value = "INVOKE",
            target = "Lnet/lopymine/itp/family/utils/FamilySafeRenderExecutor;submit(Ljava/lang/Runnable;)V"))
    private static void auram$deliverOrCancel(Runnable render, Operation<Void> enqueue,
                                               @Local(argsOnly = true) Consumer<?> completion) {
        Runnable safe = () -> {
            try {
                render.run();
            } catch (RuntimeException | Error failure) {
                completion.accept(null);
                LogUtils.getLogger().error("Item Particles failed to render a batch", failure);
            }
        };
        if (RenderSystem.isOnRenderThread()) safe.run();
        else enqueue.call(safe);
    }

    // Supplier-backed Forge buckets leave the vanilla content field null.
    @Redirect(method = "createFluidImage", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, remap = true,
            target = "Lnet/minecraft/world/item/BucketItem;content:Lnet/minecraft/world/level/material/Fluid;"))
    private static Fluid auram$resolveBucketFluid(BucketItem bucket) {
        return bucket.getFluid();
    }

    @WrapOperation(method = "lambda$renderFluidsIntoImages$2", at = @At(value = "INVOKE",
            target = "Lnet/lopymine/itp/family/generation/ItemRendering;createFluidImage(Lnet/minecraft/world/item/BucketItem;)Lnet/lopymine/itp/utils/iac/RenderedFluidImage;"))
    private static RenderedFluidImage auram$reuseBucket(BucketItem bucket, Operation<RenderedFluidImage> original) {
        return FluidRenderBatch.image(bucket, original);
    }
}
