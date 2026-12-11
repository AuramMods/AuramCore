package art.arcane.auram.mixin.itemparticles;

import art.arcane.auram.client.particles.FluidRenderBatch;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "net.lopymine.itp.family.utils.FamilySafeRenderExecutor", remap = false)
abstract class FamilyExecutorMixin {
    @WrapMethod(method = "run")
    private static void auram$shareFluidPixels(Operation<Void> drain) {
        if (RenderSystem.isOnRenderThread()) FluidRenderBatch.drain(drain);
        else drain.call();
    }
}
