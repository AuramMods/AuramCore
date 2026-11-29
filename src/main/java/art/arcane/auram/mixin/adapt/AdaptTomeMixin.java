package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.UiSprites;
import art.arcane.adapt.client.ui.UiTexture;
import art.arcane.adapt.client.ui.kit.UiTome;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = UiTome.class, remap = false)
abstract class AdaptTomeMixin {
    @WrapOperation(method = "check", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/UiSprites;texture(Ljava/lang/String;)Lart/arcane/adapt/client/ui/UiTexture;"))
    private static UiTexture auram$useDarkCheckbox(UiSprites sprites, String id, Operation<UiTexture> original) {
        return null;
    }
}
