package art.arcane.auram.mixin.controllable;

import art.arcane.auram.client.menu.AuramMenu;
import com.mrcrayfish.controllable.client.ControllerInput;
import com.mrcrayfish.controllable.client.input.Buttons;
import com.mrcrayfish.controllable.client.input.Controller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ControllerInput.class, remap = false)
abstract class ControllerMenuTabsMixin {
    @Inject(method = "handleButtonInput", at = @At(value = "INVOKE",
            target = "Lcom/mrcrayfish/controllable/client/binding/ButtonBinding;setButtonState(IZ)V"), cancellable = true)
    private void auram$cycleMenuTabs(Controller controller, int button, boolean pressed, boolean virtual, CallbackInfo ci) {
        if (!pressed || virtual) return;
        int direction = switch (button) {
            case Buttons.LEFT_BUMPER -> -1;
            case Buttons.RIGHT_BUMPER -> 1;
            default -> 0;
        };
        if (direction != 0 && AuramMenu.cycleControllerTabs(direction)) ci.cancel();
    }
}
