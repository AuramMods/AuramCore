package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.StaticIngredientTooltips;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.common.util.SafeIngredientUtil;
import mezz.jei.gui.ingredients.ListElementInfoTooltip;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(value = SafeIngredientUtil.class, remap = false)
abstract class JeiStaticTooltipRendererMixin {
    // The four-argument overload only chooses a flag and delegates to this one.
    @WrapOperation(method = "getTooltip(Lmezz/jei/api/gui/builder/ITooltipBuilder;Lmezz/jei/api/runtime/IIngredientManager;"
            + "Lmezz/jei/api/ingredients/IIngredientRenderer;Lmezz/jei/api/ingredients/ITypedIngredient;"
            + "Lnet/minecraft/world/item/TooltipFlag$Default;)V", at = @At(value = "INVOKE", target =
            "Lmezz/jei/api/ingredients/IIngredientRenderer;getTooltip(Lmezz/jei/api/gui/builder/ITooltipBuilder;Ljava/lang/Object;Lnet/minecraft/world/item/TooltipFlag;)V"))
    private static void auram$usePreparedLines(IIngredientRenderer<?> renderer, ITooltipBuilder tooltip, Object ingredient,
                                               TooltipFlag flag, Operation<Void> original) {
        if (tooltip instanceof ListElementInfoTooltip) {
            if (!StaticIngredientTooltips.fluid(renderer, tooltip, ingredient, flag))
                StaticIngredientTooltips.render(() -> original.call(renderer, tooltip, ingredient, flag));
        } else {
            original.call(renderer, tooltip, ingredient, flag);
        }
    }
}
