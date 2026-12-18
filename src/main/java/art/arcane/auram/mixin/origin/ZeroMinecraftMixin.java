package art.arcane.auram.mixin.origin;

import art.arcane.auram.client.origin.OriginClient;
import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class ZeroMinecraftMixin {
    @Inject(method = "setLevel", at = @At("HEAD"))
    private void auram$clearToastsAcrossZero(ClientLevel nextLevel, CallbackInfo ci) {
        Minecraft client = (Minecraft) (Object) this;
        if (nextLevel != client.level && (ZeroDimension.contains(client.level) || ZeroDimension.contains(nextLevel))) {
            client.getToasts().clear();
        }
    }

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
