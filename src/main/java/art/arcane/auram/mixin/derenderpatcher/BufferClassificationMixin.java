package art.arcane.auram.mixin.derenderpatcher;

import art.arcane.auram.draconic.client.DraconicRenderTypes;
import com.bawnorton.mixinsquared.TargetHandler;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.irisshaders.batchedentityrendering.impl.BufferSegmentRenderer;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BufferSegmentRenderer.class, priority = 1500, remap = false)
abstract class BufferClassificationMixin {
    @TargetHandler(mixin = "com.derenderpatcher.mixins.MixinBufferSegmentRenderer",
            name = "derenderpatcher$drawCodeChickenVbo")
    @WrapOperation(method = "@MixinSquared:Handler", at = @At(value = "INVOKE",
            target = "Lnet/irisshaders/batchedentityrendering/impl/BufferSegmentRenderer;derenderpatcher$isDraconicRenderType(Lnet/minecraft/client/renderer/RenderType;)Z"))
    private boolean auram$classify(RenderType type, Operation<Boolean> original) {
        return DraconicRenderTypes.classify(type, original);
    }
}
