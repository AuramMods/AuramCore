package art.arcane.auram.mixin.controls;

import art.arcane.auram.client.controls.ClientControls;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.extensions.IForgeKeyMapping;
import net.minecraftforge.client.settings.KeyModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
abstract class KeyMappingControlsMixin implements IForgeKeyMapping {
    @Inject(method = "setKey", at = @At("RETURN"))
    private void auram$keyChanged(InputConstants.Key key, CallbackInfo ci) {
        ClientControls.nativeEdit((KeyMapping) (Object) this);
    }

    @Inject(method = "setKeyModifierAndCode", at = @At("RETURN"), remap = false)
    private void auram$chordChanged(KeyModifier modifier, InputConstants.Key key, CallbackInfo ci) {
        ClientControls.nativeEdit((KeyMapping) (Object) this);
    }

    @Override
    public void setToDefault() {
        if (!ClientControls.resetNative((KeyMapping) (Object) this)) IForgeKeyMapping.super.setToDefault();
    }
}
