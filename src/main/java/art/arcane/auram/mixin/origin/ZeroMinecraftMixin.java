package art.arcane.auram.mixin.origin;

import art.arcane.auram.client.menu.OriginClient;
import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class ZeroMinecraftMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void auram$verifyOriginScreen(CallbackInfo ci) {
        OriginClient.tick((Minecraft) (Object) this);
    }

    @Inject(method = "handleKeybinds", at = @At("HEAD"), cancellable = true)
    private void auram$blockWorldBindings(CallbackInfo ci) {
        if (ZeroDimension.contains(((Minecraft) (Object) this).level)) {
            KeyMapping.releaseAll();
            KeyMapping.resetToggleKeys();
            ci.cancel();
        }
    }
}
