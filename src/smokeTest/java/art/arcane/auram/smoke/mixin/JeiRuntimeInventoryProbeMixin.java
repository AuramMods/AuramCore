package art.arcane.auram.smoke.mixin;

import art.arcane.auram.smoke.WorldLoadClientCapture;
import mezz.jei.api.IModPlugin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Consumer;

@Pseudo
@Mixin(targets = "mezz.jei.library.load.PluginCaller", remap = false)
abstract class JeiRuntimeInventoryProbeMixin {
    @Inject(method = "callOnPlugins", at = @At("HEAD"))
    private static void auram$openInventory(String phase, List<IModPlugin> plugins, Consumer<IModPlugin> call,
                                            CallbackInfo info) {
        if (phase.equals("Sending Runtime")) WorldLoadClientCapture.openInventoryForJeiRuntime();
    }
}
