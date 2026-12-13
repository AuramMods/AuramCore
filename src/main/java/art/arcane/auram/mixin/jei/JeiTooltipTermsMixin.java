package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiTooltipTerms;
import mezz.jei.gui.ingredients.ListElementInfoTooltip;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Set;

@Pseudo
@Mixin(value = ListElementInfoTooltip.class, remap = false)
abstract class JeiTooltipTermsMixin {
    @Shadow @Final private List<FormattedText> tooltip;

    @Inject(method = "getStrings", at = @At("HEAD"), cancellable = true)
    private void auram$staticTooltipLines(CallbackInfoReturnable<Set<String>> ci) {
        ci.setReturnValue(JeiTooltipTerms.extract(tooltip));
    }
}
