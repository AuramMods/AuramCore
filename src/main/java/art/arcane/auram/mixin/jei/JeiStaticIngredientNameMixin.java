package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStaticIngredientNames;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.library.plugins.vanilla.ingredients.ItemStackHelper;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mezz.jei.gui.ingredients.DisplayNameUtil", remap = false)
abstract class JeiStaticIngredientNameMixin {
    @Inject(method = "getLowercaseDisplayNameForSearch", at = @At("HEAD"), cancellable = true)
    private static void auram$reuseStaticNames(Object ingredient, IIngredientHelper<?> helper,
                                               CallbackInfoReturnable<String> callback) {
        if (ingredient instanceof ItemStack stack && helper.getClass() == ItemStackHelper.class) {
            String name = JeiStaticIngredientNames.searchName(stack);
            if (name != null) callback.setReturnValue(name);
        }
    }
}
