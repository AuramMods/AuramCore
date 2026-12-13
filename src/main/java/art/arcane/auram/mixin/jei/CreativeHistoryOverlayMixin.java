package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.creative.CreativeSidebarScreen;
import mezz.jei.common.config.HistoryDisplaySide;
import mezz.jei.gui.overlay.bookmarks.history.LookupHistoryOverlay;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(value = LookupHistoryOverlay.class, remap = false)
abstract class CreativeHistoryOverlayMixin {
    @Shadow @Final private HistoryDisplaySide ownerDisplaySide;

    @Inject(method = "isListDisplayed", at = @At("HEAD"), cancellable = true)
    private void auram$reserveGrid(CallbackInfoReturnable<Boolean> cir) {
        if (ownerDisplaySide != HistoryDisplaySide.LEFT) return;
        var bar = CreativeSidebarScreen.current();
        if (bar != null && !bar.bookmarks()) cir.setReturnValue(false);
    }
}
