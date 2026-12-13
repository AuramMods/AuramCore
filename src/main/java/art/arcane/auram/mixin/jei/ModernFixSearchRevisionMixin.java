package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiSearchState;
import mezz.jei.gui.ingredients.IngredientFilter;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.ref.WeakReference;
import java.util.List;

@Pseudo
@Mixin(targets = "org.embeddedt.modernfix.searchtree.JEIBackedSearchTree", remap = false)
abstract class ModernFixSearchRevisionMixin {
    @Shadow private String lastSearchText;
    @Unique private WeakReference<JeiSearchState.Filter> auram$filter;
    @Unique private long auram$revision;

    @Inject(method = "searchJEI", at = @At("HEAD"))
    private void auram$invalidatePreviousQuery(IngredientFilter filter, String text, CallbackInfoReturnable<List<ItemStack>> ci) {
        var current = (JeiSearchState.Filter) filter;
        long revision = current.auram$searchRevision();
        if (auram$filter == null || current != auram$filter.get() || revision != auram$revision) {
            auram$filter = new WeakReference<>(current);
            auram$revision = revision;
            lastSearchText = null;
        }
    }
}
