package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.creative.CreativeSidebarScreen;
import mezz.jei.common.config.HistoryDisplaySide;
import mezz.jei.common.config.IClientConfig;
import mezz.jei.gui.input.UserInput;
import mezz.jei.gui.overlay.bookmarks.history.LookupHistoryButton;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(value = LookupHistoryButton.class, remap = false)
abstract class CreativeHistoryButtonMixin {
    @Shadow @Final private IClientConfig clientConfig;

    @Inject(method = "onMouseClicked", at = @At("RETURN"))
    private void auram$showHistory(UserInput input, CallbackInfoReturnable<Boolean> cir) {
        var bar = CreativeSidebarScreen.current();
        if (bar != null && !input.isSimulate() && clientConfig.getLookupHistoryDisplaySide() == HistoryDisplaySide.LEFT
                && clientConfig.isLookupHistoryEnabled()) bar.bookmarks(true);
    }
}
