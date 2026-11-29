package art.arcane.auram.mixin.adapt;

import art.arcane.auram.client.adapt.AdaptDarkPalette;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = "art.arcane.adapt.client.hud.AbilityWidget", remap = false)
abstract class AdaptAbilityBadgeMixin {
    @ModifyConstant(method = "glyph", constant = @Constant(intValue = 0xe6f6edd8))
    private int auram$darkenChargeBadge(int color) {
        return (color & 0xff000000) | (AdaptDarkPalette.TOOLTIP & 0xffffff);
    }
}
