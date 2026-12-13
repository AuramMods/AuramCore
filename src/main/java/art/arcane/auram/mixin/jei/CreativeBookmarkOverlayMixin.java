package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.creative.CreativeSidebar;
import art.arcane.auram.client.creative.CreativeSidebarScreen;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.api.gui.handlers.IGuiProperties;
import mezz.jei.common.config.IClientToggleState;
import mezz.jei.common.util.ImmutableRect2i;
import mezz.jei.gui.elements.GuiIconToggleButton;
import mezz.jei.gui.overlay.bookmarks.BookmarkOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(value = BookmarkOverlay.class, remap = false)
abstract class CreativeBookmarkOverlayMixin {
    @Shadow @Final private GuiIconToggleButton bookmarkButton;
    @Shadow @Final private GuiIconToggleButton historyButton;
    @Shadow private void onScreenPropertiesChanged() { throw new AssertionError(); }
    @Unique private boolean auram$moved;
    @Unique private int auram$x, auram$y;

    @WrapOperation(method = "isListDisplayed", at = @At(value = "INVOKE",
        target = "Lmezz/jei/common/config/IClientToggleState;isBookmarkOverlayEnabled()Z"))
    private boolean auram$panelMode(IClientToggleState state, Operation<Boolean> vanilla) {
        var bar = CreativeSidebarScreen.current();
        return bar == null ? vanilla.call(state) : bar.bookmarks() && state.isOverlayEnabled();
    }

    @Inject(method = "updateBounds", at = @At("RETURN"))
    private void auram$layout(IGuiProperties properties, CallbackInfo ci) {
        auram$moved = false;
        var bar = CreativeSidebarScreen.current();
        if (bar != null) auram$place(bar);
    }

    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void auram$followPanel(Minecraft mc, GuiGraphics g, int x, int y, float tick, CallbackInfo ci) {
        var bar = CreativeSidebarScreen.of(mc.screen);
        if (bar != null) auram$place(bar);
        else if (auram$moved) {
            auram$moved = false;
            onScreenPropertiesChanged();
        }
    }

    @Unique private void auram$place(CreativeSidebar bar) {
        int x = bar.controlsX(), y = bar.controlsY();
        if (auram$moved && x == auram$x && y == auram$y) return;
        auram$x = x;
        auram$y = y;
        auram$moved = true;
        bookmarkButton.updateBounds(new ImmutableRect2i(x, y, 20, 20));
        historyButton.updateBounds(new ImmutableRect2i(x + 22, y, 20, 20));
    }
}
