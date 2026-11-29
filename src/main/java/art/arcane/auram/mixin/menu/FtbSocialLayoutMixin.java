package art.arcane.auram.mixin.menu;

import art.arcane.auram.client.menu.AuramMenu;
import art.arcane.auram.client.menu.FtbSocialMenu;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ftb.mods.ftblibrary.ui.BaseScreen;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BaseScreen.class, remap = false)
abstract class FtbSocialLayoutMixin {
    @WrapOperation(method = "initGui", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftblibrary/ui/BaseScreen;onInit()Z"))
    private boolean auram$sizeSocialContent(BaseScreen gui, Operation<Boolean> original) {
        boolean initialized = original.call(gui);
        if (!initialized) return false;
        var page = FtbSocialMenu.root(gui);
        if (page == null) return true;
        int width = gui.getScreen().getGuiScaledWidth();
        int height = Math.max(1, gui.getScreen().getGuiScaledHeight() - AuramMenu.BAR_HEIGHT);
        if (page == gui) {
            gui.setSize(width, height);
        } else {
            gui.setSize(Math.min(gui.width, Math.max(1, width - 16)),
                    Math.min(gui.height, Math.max(1, height - 16)));
        }
        return true;
    }

    @Inject(method = "getY", at = @At("HEAD"), cancellable = true)
    private void auram$positionSocialContent(CallbackInfoReturnable<Integer> result) {
        BaseScreen gui = (BaseScreen) (Object) this;
        if (FtbSocialMenu.root(gui) != null) {
            int free = gui.getScreen().getGuiScaledHeight() - AuramMenu.BAR_HEIGHT - gui.height;
            result.setReturnValue(AuramMenu.BAR_HEIGHT + Math.max(0, free / 2));
        }
    }

    @Inject(method = "drawDefaultBackground", at = @At("HEAD"), cancellable = true)
    private void auram$showSocialBackdrop(GuiGraphics graphics, CallbackInfoReturnable<Boolean> result) {
        if (FtbSocialMenu.root((BaseScreen) (Object) this) != null) result.setReturnValue(false);
    }
}
