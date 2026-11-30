package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.launch.ClientLoadingProgress;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldSelectionList.WorldListEntry.class)
abstract class WorldListProgressMixin {
    @Inject(method = "loadWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/worldselection/WorldSelectionList$WorldListEntry;queueLoadScreen()V"))
    private void auram$startBeforeReadingWorldData(CallbackInfo ci) {
        ClientLoadingProgress.loadWorld();
    }
}
