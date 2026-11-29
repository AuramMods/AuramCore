package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.adapt.client.ui.kit.ProgressBar;
import art.arcane.adapt.client.ui.kit.UiTheme;
import art.arcane.auram.client.adapt.AdaptDarkPalette;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ProgressBar.class, remap = false)
abstract class AdaptProgressColorsMixin {
    @Inject(method = "fillColor", at = @At("HEAD"), cancellable = true)
    private static void auram$useSkillFill(int color, UiTheme theme, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(AdaptDarkPalette.bar(color, theme.tooltip()));
    }

    @ModifyArg(method = "framed", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/kit/UiTome;softEdge(Lart/arcane/adapt/client/ui/UiDraw;IIIII)V"), index = 5)
    private static int auram$frameTrack(int color) {
        return AdaptDarkPalette.BORDER;
    }

    @ModifyArg(method = "framed", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lart/arcane/adapt/client/ui/UiDraw;fill(IIIII)V"), index = 4)
    private static int auram$darkProgressTrack(int color) {
        return AdaptDarkPalette.TRACK;
    }

    @WrapOperation(method = "framed", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/kit/UiContrast;darkenFor(IID)I"))
    private static int auram$lightenSkillFill(int color, int backdrop, double contrast, Operation<Integer> original) {
        return AdaptDarkPalette.bar(color, AdaptDarkPalette.TRACK);
    }
}
