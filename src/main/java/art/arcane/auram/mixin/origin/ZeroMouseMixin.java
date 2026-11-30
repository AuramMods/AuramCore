package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class ZeroMouseMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = {"onPress", "onScroll"}, at = @At("HEAD"), cancellable = true)
    private void auram$blockWorldMouse(CallbackInfo ci) {
        if (minecraft.screen == null && ZeroDimension.contains(minecraft.level)) ci.cancel();
    }
}
