package art.arcane.auram.mixin.horizon;

import art.arcane.auram.client.horizon.ImpostorReadbacks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class ReadbackShutdownMixin {
    @Inject(method = {"clearLevel(Lnet/minecraft/client/gui/screens/Screen;)V", "close"}, at = @At("HEAD"))
    private void auram$finishTransfers(CallbackInfo ci) {
        ImpostorReadbacks.drain(true);
    }
}
