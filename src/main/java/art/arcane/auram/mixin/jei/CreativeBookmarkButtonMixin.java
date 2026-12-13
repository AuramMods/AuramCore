package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.creative.CreativeSidebarScreen;
import mezz.jei.gui.input.UserInput;
import mezz.jei.gui.overlay.bookmarks.BookmarkButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(value = BookmarkButton.class, remap = false)
abstract class CreativeBookmarkButtonMixin {
    @Inject(method = "onMouseClicked", at = @At("HEAD"), cancellable = true)
    private void auram$switchPanel(UserInput input, CallbackInfoReturnable<Boolean> cir) {
        var bar = CreativeSidebarScreen.current();
        if (bar == null) return;
        if (!input.isSimulate()) bar.bookmarks(!bar.bookmarks());
        cir.setReturnValue(true);
    }

    @Inject(method = "isIconToggledOn", at = @At("HEAD"), cancellable = true)
    private void auram$showPanelState(CallbackInfoReturnable<Boolean> cir) {
        var bar = CreativeSidebarScreen.current();
        if (bar != null) cir.setReturnValue(bar.bookmarks());
    }
}
