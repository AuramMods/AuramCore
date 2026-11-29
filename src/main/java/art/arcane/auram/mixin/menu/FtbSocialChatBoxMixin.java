package art.arcane.auram.mixin.menu;

import dev.ftb.mods.ftblibrary.ui.TextBox;
import dev.ftb.mods.ftblibrary.ui.Theme;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "dev.ftb.mods.ftbteams.client.gui.MyTeamScreen$ChatBox", remap = false)
abstract class FtbSocialChatBoxMixin {
    @Inject(method = "drawTextBox", at = @At("HEAD"), cancellable = true)
    private void auram$drawSocialChatInput(GuiGraphics graphics, Theme theme, int x, int y, int width, int height,
                                           CallbackInfo ci) {
        boolean focused = ((TextBox) (Object) this).isFocused();
        graphics.fill(x, y, x + width, y + height, 0xce142333);
        graphics.fill(x, y, x + width, y + 1, focused ? 0xff73c6c5 : 0xff354956);
        ci.cancel();
    }
}
