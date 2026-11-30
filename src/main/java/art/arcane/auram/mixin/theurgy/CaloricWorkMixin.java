package art.arcane.auram.mixin.theurgy;

import art.arcane.auram.compat.theurgy.TheurgyProgress;
import com.klikli_dev.theurgy.content.apparatus.caloricfluxemitter.CaloricFluxEmitterBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CaloricFluxEmitterBlockEntity.class, remap = false)
abstract class CaloricWorkMixin {
    @Inject(method = "tickServer", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lcom/klikli_dev/theurgy/content/capability/HeatReceiver;setHotUntil(J)V"))
    private void auram$recordPaidHeat(CallbackInfo ci) {
        TheurgyProgress.heated((CaloricFluxEmitterBlockEntity) (Object) this, "caloric");
    }
}
