package art.arcane.auram.mixin.terramity;

import art.arcane.auram.compat.terramity.ChthonianVoidShader;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mcreator.terramity.ChthonianVoidBlockEntityRenderer", remap = false)
abstract class ChthonianVoidRendererMixin {
    @Inject(method = "lambda$static$0()Lnet/minecraft/client/renderer/ShaderInstance;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void auram$useRegisteredShader(CallbackInfoReturnable<ShaderInstance> result) {
        ShaderInstance shader = ChthonianVoidShader.current();
        if (shader != null) result.setReturnValue(shader);
    }
}
