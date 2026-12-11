package art.arcane.auram.mixin.horizon;

import art.arcane.auram.client.horizon.ImpostorReadbacks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas", remap = false)
abstract class AtlasPumpMixin {
    @Inject(method = "bakeQueued", at = @At(value = "INVOKE",
            target = "Lfr/clixmods/livinghorizon/render/impostor/ImpostorAtlas;finishPictured()V"))
    private static void auram$readReadyTransfers(CallbackInfo ci) {
        ImpostorReadbacks.drain(false);
    }
}
