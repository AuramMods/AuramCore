package art.arcane.auram.mixin.controllable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mrcrayfish.controllable.client.input.ControllerManager;
import com.mrcrayfish.controllable.client.input.sdl2.SDL2ControllerManager;
import com.mrcrayfish.controllable_sdl.api.error.SdlError;
import com.mrcrayfish.controllable_sdl.api.joystick.SdlJoystick;
import org.lwjgl.system.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SDL2ControllerManager.class, remap = false)
abstract class SdlControllerManagerMixin extends ControllerManager {
    @Unique
    private static final Logger auram$logger = LoggerFactory.getLogger("Auram/Controllable");

    @WrapOperation(method = "init", at = @At(value = "INVOKE",
            target = "Lcom/mrcrayfish/controllable_sdl/api/Sdl;SDL_Init(I)I"))
    private int auram$reportSdlInitialization(int flags, Operation<Integer> original) {
        int result = original.call(flags);
        if (result == 0) {
            auram$logger.info("Controllable SDL initialized");
        } else {
            auram$logger.warn("Controllable SDL failed to initialize ({}): {}", result, SdlError.SDL_GetError());
        }
        return result;
    }

    @Inject(method = "getRawControllerCount", at = @At("HEAD"))
    private void auram$detectMacControllers(CallbackInfoReturnable<Integer> callback) {
        // Controllable only updates SDL while reading an open controller. Poll for device changes while waiting for one.
        if (Platform.get() == Platform.MACOSX && getActiveController() == null) {
            SdlJoystick.SDL_JoystickUpdate();
        }
    }
}
