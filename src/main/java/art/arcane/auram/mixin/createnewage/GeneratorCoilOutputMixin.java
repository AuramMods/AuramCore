package art.arcane.auram.mixin.createnewage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.antarcticgardens.cna.content.electricity.generation.coil.GeneratorCoilBlockEntity", remap = false)
abstract class GeneratorCoilOutputMixin {
    @Shadow private int generatedEnergy;

    @Inject(method = "tick()V", at = @At("TAIL"))
    private void auram$scaleGeneratedEnergy(CallbackInfo ci) {
        generatedEnergy = (int) Math.min(Integer.MAX_VALUE, generatedEnergy * 10L);
    }
}
