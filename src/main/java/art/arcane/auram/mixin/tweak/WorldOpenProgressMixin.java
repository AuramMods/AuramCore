package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.launch.ClientLoadingProgress;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldOpenFlows.class)
abstract class WorldOpenProgressMixin {
    @Inject(method = "doLoadLevel", at = @At("HEAD"), remap = false)
    private void auram$startWorldLoad(CallbackInfo ci) {
        ClientLoadingProgress.loadWorld();
    }

    @Inject(method = {"createFreshLevel", "createLevelFromExistingSettings"}, at = @At("HEAD"))
    private void auram$startWorldCreation(CallbackInfo ci) {
        ClientLoadingProgress.createWorld();
    }
}
