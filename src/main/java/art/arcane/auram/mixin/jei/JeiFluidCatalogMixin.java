package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.StaticIngredientTooltips;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import mezz.jei.common.platform.IPlatformFluidHelperInternal;
import mezz.jei.forge.platform.FluidHelper;
import mezz.jei.library.plugins.vanilla.VanillaPlugin;
import mezz.jei.library.render.FluidTankRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(value = VanillaPlugin.class, remap = false)
abstract class JeiFluidCatalogMixin {
    @ModifyExpressionValue(method = "registerFluidIngredients", at = @At(value = "NEW", target =
            "(Lmezz/jei/common/platform/IPlatformFluidHelperInternal;)Lmezz/jei/library/render/FluidTankRenderer;"))
    private FluidTankRenderer<?> auram$rememberItemListRenderer(FluidTankRenderer<?> renderer,
            @Local(argsOnly = true) IPlatformFluidHelperInternal<?> helper) {
        if (helper.getClass() == FluidHelper.class) StaticIngredientTooltips.stockFluidRenderer(renderer);
        return renderer;
    }
}
