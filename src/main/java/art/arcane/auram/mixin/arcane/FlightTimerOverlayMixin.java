package art.arcane.auram.mixin.arcane;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stal111.forbidden_arcanus.client.gui.overlay.FlightTimerOverlay;
import net.minecraft.SharedConstants;
import net.valhelsia.valhelsia_core.api.common.counter.SimpleCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FlightTimerOverlay.class, remap = false)
abstract class FlightTimerOverlayMixin {
    @WrapOperation(method = "lambda$render$0", at = @At(value = "INVOKE",
            target = "Lnet/valhelsia/valhelsia_core/api/common/counter/SimpleCounter;isActive()Z"))
    private static boolean auram$hasVisibleFlightTime(SimpleCounter counter, Operation<Boolean> original) {
        // The overlay truncates ticks to whole seconds, so 0–19 ticks display as 00:00.
        return original.call(counter) && counter.getValue() >= SharedConstants.TICKS_PER_SECOND;
    }
}
