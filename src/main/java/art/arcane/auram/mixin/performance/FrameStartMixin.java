package art.arcane.auram.mixin.performance;

import art.arcane.auram.client.performance.ClientTickBudget;
import art.arcane.auram.client.performance.FrameActivity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class FrameStartMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void auram$frame(CallbackInfo ci) {
        ClientTickBudget.INSTANCE.beginFrame();
        FrameActivity.frameStart();
    }

    @ModifyExpressionValue(method = "runTick", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I", remap = false))
    private int auram$limitCatchUp(int vanilla) {
        return ClientTickBudget.INSTANCE.loopLimit(vanilla, ((Minecraft) (Object) this).level, System.nanoTime());
    }

    @WrapOperation(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;tick()V"))
    private void auram$runDueTick(Minecraft client, Operation<Void> original) {
        ClientTickBudget.INSTANCE.startLoopTick(System.nanoTime());
        original.call(client);
    }

    @WrapOperation(method = "runTick", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;limitDisplayFPS(I)V", remap = false))
    private void auram$pace(int limit, Operation<Void> original) {
        long start = FrameActivity.start();
        try {
            original.call(limit);
        } finally {
            FrameActivity.finish(FrameActivity.Lane.LIMIT, start);
        }
    }
}
