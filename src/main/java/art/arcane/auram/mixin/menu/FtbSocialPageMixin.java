package art.arcane.auram.mixin.menu;

import dev.ftb.mods.ftblibrary.ui.Panel;
import dev.ftb.mods.ftblibrary.ui.Theme;
import dev.ftb.mods.ftbteams.client.gui.MyTeamScreen;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MyTeamScreen.class, remap = false)
abstract class FtbSocialPageMixin {
    @Shadow private Panel memberPanel;

    @Inject(method = "drawBackground", at = @At("HEAD"), cancellable = true)
    private void auram$drawSocialPanels(GuiGraphics graphics, Theme theme, int x, int y, int width, int height,
                                        CallbackInfo ci) {
        int headerBottom = y + memberPanel.getPosY();
        int divider = x + memberPanel.getPosX() + memberPanel.width;
        graphics.fillGradient(x, y, x + width, headerBottom, 0xbb162636, 0x8c101c2c);
        graphics.fillGradient(x, headerBottom, divider, y + height, 0x70213345, 0x40121c2a);
        graphics.fill(x, headerBottom - 1, x + width, headerBottom, 0xff354956);
        graphics.fill(divider, headerBottom, divider + 1, y + height, 0xff354956);
        ci.cancel();
    }
}
