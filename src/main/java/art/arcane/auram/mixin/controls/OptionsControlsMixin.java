package art.arcane.auram.mixin.controls;

import art.arcane.auram.client.controls.ClientControls;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
abstract class OptionsControlsMixin {
    @Inject(method = "load(Z)V", at = @At("HEAD"), remap = false)
    private void auram$beforeControlsLoad(boolean limited, CallbackInfo ci) {
        ClientControls.beginLoad((Options) (Object) this);
    }

    @Inject(method = "load(Z)V", at = @At("RETURN"), remap = false)
    private void auram$afterControlsLoad(boolean limited, CallbackInfo ci) {
        ClientControls.endLoad((Options) (Object) this, limited);
    }

    @Inject(method = "save", at = @At("HEAD"))
    private void auram$saveControls(CallbackInfo ci) {
        ClientControls.beforeSave((Options) (Object) this);
    }
}
