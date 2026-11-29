package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.kit.UiTheme;
import art.arcane.auram.client.adapt.AdaptDarkPalette;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = UiTheme.class, remap = false)
abstract class AdaptUiThemeMixin {
    @Shadow @Final @Mutable public static UiTheme DEFAULT;
    @Shadow @Final public static int[] INK;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void auram$useDarkTheme(CallbackInfo ci) {
        DEFAULT = AdaptDarkPalette.theme(DEFAULT);
        System.arraycopy(AdaptDarkPalette.LEGACY_TEXT, 0, INK, 0, INK.length);
    }

    @ModifyArg(method = "withAccent", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/kit/UiTheme;<init>(IIIIIIIIIIIIIIIIIIIIIIIIIIIII[I)V"), index = 0)
    private int auram$tintSkillPanel(int panel, @Local(argsOnly = true) int accent) {
        return AdaptDarkPalette.page(accent);
    }
}
