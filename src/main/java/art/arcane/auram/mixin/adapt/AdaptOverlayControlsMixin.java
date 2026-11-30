package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.screen.AdaptationScreen;
import art.arcane.auram.client.adapt.InsightVisibility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(value = AdaptationScreen.class, remap = false)
abstract class AdaptOverlayControlsMixin {
    // Adapt's binary switches do not use the choice rank when building the panel.
    @ModifyArgs(method = "refresh", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/screen/PreferencePanel;update(Lart/arcane/adapt/client/view/PreferenceOwner;Ljava/lang/String;Ljava/util/List;Ljava/util/List;Lart/arcane/adapt/client/view/PlayerView;ILjava/lang/String;)V"))
    private void auram$hideLockedOverlayControls(Args args) {
        args.set(2, InsightVisibility.visibleOverlayControls(args.get(1), args.get(5), args.get(2)));
    }
}
