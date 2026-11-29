package art.arcane.auram.mixin.menu;

import dev.ftb.mods.ftblibrary.ui.Theme;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "dev.ftb.mods.ftbteams.client.gui.MyTeamScreen$ChatPanel", remap = false)
abstract class FtbSocialChatPanelMixin {
    @Inject(method = "drawBackground", at = @At("HEAD"), cancellable = true)
    private void auram$drawSocialChat(GuiGraphics graphics, Theme theme, int x, int y, int width, int height,
                                      CallbackInfo ci) {
        graphics.fillGradient(x, y, x + width, y + height, 0x60152131, 0x580a121e);
        ci.cancel();
    }
}
