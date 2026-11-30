package art.arcane.auram.mixin.enderio;

import net.minecraftforge.event.entity.player.PlayerEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.enderio.enderio.AlphaWarning", remap = false)
abstract class AlphaWarningMixin {
    @Inject(method = "playerJoin", at = @At("HEAD"), cancellable = true)
    private static void auram$skipAlphaWarning(PlayerEvent.PlayerLoggedInEvent event, CallbackInfo ci) {
        ci.cancel();
    }
}
