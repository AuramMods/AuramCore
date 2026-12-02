package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import art.arcane.auram.client.jei.JeiVanillaIngredients;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import mezz.jei.common.util.StackHelper;
import mezz.jei.library.plugins.vanilla.ingredients.ItemStackListFactory;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.List;
import java.util.Set;

@Pseudo
@Mixin(value = ItemStackListFactory.class, remap = false)
abstract class DeferredJeiVanillaIngredientsMixin {
    @Shadow @Final private static Logger LOGGER;

    @Shadow
    private static void addFromTab(Collection<ItemStack> tabItems, String displayType, CreativeModeTab tab,
                                   StackHelper stackHelper, List<ItemStack> items, Set<Object> itemKeys) {
        throw new AssertionError();
    }

    @Inject(method = "create", at = @At("HEAD"), cancellable = true)
    private static void auram$reusePreparedList(StackHelper stackHelper, CallbackInfoReturnable<List<ItemStack>> ci) {
        List<ItemStack> items = JeiVanillaIngredients.prepared();
        if (items != null) ci.setReturnValue(items);
    }

    @WrapOperation(method = "create", at = @At(value = "INVOKE", remap = true, target =
            "Lnet/minecraft/world/item/CreativeModeTabs;allTabs()Ljava/util/List;"))
    private static List<CreativeModeTab> auram$enumerateTabsBetweenFrames(Operation<List<CreativeModeTab>> original,
            @Local(argsOnly = true) StackHelper stackHelper, @Local List<ItemStack> items,
            @Local Set<Object> itemKeys, @Local CreativeModeTab.ItemDisplayParameters parameters) {
        var tabs = original.call();
        if (!JeiVanillaIngredients.isPlanning()) return tabs;
        for (var tab : tabs) {
            if (tab.getType() == CreativeModeTab.Type.CATEGORY) {
                JeiStartWork.later(() -> auram$collectTab(tab, parameters, stackHelper, items, itemKeys));
            }
        }
        return List.of();
    }

    @WrapOperation(method = "create", at = @At(value = "INVOKE", target =
            "Lmezz/jei/library/plugins/vanilla/ingredients/ItemStackListFactory;addItemsFromRegistries"
                    + "(Lmezz/jei/common/util/StackHelper;Ljava/util/List;Ljava/util/Set;Lnet/minecraft/world/flag/FeatureFlagSet;)V"))
    private static void auram$collectHiddenAfterTabs(StackHelper helper, List<ItemStack> items, Set<Object> itemKeys,
                                                     FeatureFlagSet features, Operation<Void> original) {
        if (JeiVanillaIngredients.isPlanning()) {
            JeiStartWork.later(() -> original.call(helper, items, itemKeys, features));
        } else {
            original.call(helper, items, itemKeys, features);
        }
    }

    private static void auram$collectTab(CreativeModeTab tab, CreativeModeTab.ItemDisplayParameters parameters,
                                         StackHelper helper, List<ItemStack> items, Set<Object> itemKeys) {
        try {
            tab.buildContents(parameters);
        } catch (LinkageError | RuntimeException failure) {
            LOGGER.error("Item Group crashed while building contents. JEI will skip {}", tab.getDisplayName(), failure);
            return;
        }
        Collection<ItemStack> displayItems;
        Collection<ItemStack> searchItems;
        try {
            displayItems = tab.getDisplayItems();
            searchItems = tab.getSearchTabDisplayItems();
        } catch (LinkageError | RuntimeException failure) {
            LOGGER.error("Item Group crashed while getting display items. JEI will skip {}", tab.getDisplayName(), failure);
            return;
        }
        if (displayItems.isEmpty() && searchItems.isEmpty()) {
            LOGGER.warn("Item Group has no display or search items. JEI will skip {}", tab.getDisplayName());
            return;
        }
        addFromTab(displayItems, "displayItems", tab, helper, items, itemKeys);
        if (!displayItems.equals(searchItems)) addFromTab(searchItems, "searchTabDisplayItems", tab, helper, items, itemKeys);
    }
}
