package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.kit.UiRamp;
import art.arcane.auram.client.adapt.AdaptDarkPalette;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = UiRamp.class, remap = false)
abstract class AdaptUiRampMixin {
    @Shadow @Final public static int[] PAGE;
    @Shadow @Final public static int[] INK;
    @Shadow @Final public static int[] LEATHER;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void auram$darkenDrawnChrome(CallbackInfo ci) {
        int[] paper = {AdaptDarkPalette.TOOLTIP, AdaptDarkPalette.PAGE, AdaptDarkPalette.HOVER,
                AdaptDarkPalette.SURFACE, AdaptDarkPalette.PRESSED, 0xff534a64, 0xff635873, AdaptDarkPalette.BORDER};
        int[] ink = {AdaptDarkPalette.TEXT, AdaptDarkPalette.MUTED, AdaptDarkPalette.DISABLED};
        int[] cover = {0xff15121d, 0xff211b2a, 0xff302637, 0xff4a3d54, 0xff655471, 0xff8c7798};
        System.arraycopy(paper, 0, PAGE, 0, PAGE.length);
        System.arraycopy(ink, 0, INK, 0, INK.length);
        System.arraycopy(cover, 0, LEATHER, 0, LEATHER.length);
    }
}
