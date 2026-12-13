package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.CreativeCategoryContents;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;
import java.util.stream.Stream;

@Mixin(CreativeModeTabs.class)
abstract class CreativeTabGenerationMixin {
    @Shadow private static CreativeModeTab.ItemDisplayParameters CACHED_PARAMETERS;

    @Inject(method = "tryRebuildTabContents", at = @At("HEAD"))
    private static void auram$refreshGeneration(FeatureFlagSet flags, boolean operator, HolderLookup.Provider lookup,
                                                CallbackInfoReturnable<Boolean> ci) {
        if (CreativeCategoryContents.consumeInventoryInvalidation()) CACHED_PARAMETERS = null;
    }

    // Only the first stream builds categories. Vanilla fills aggregate, custom search,
    // inventory and hotbar tabs afterwards, in their registered order.
    @WrapOperation(method = "buildAllTabContents", at = @At(value = "INVOKE", ordinal = 0,
            target = "Ljava/util/stream/Stream;forEach(Ljava/util/function/Consumer;)V", remap = false))
    private static void auram$buildCategories(Stream<CreativeModeTab> stream, Consumer<CreativeModeTab> build,
                                               Operation<Void> original,
                                               @Local(argsOnly = true) CreativeModeTab.ItemDisplayParameters params) {
        Consumer<CreativeModeTab> shared = tab -> CreativeCategoryContents.inventory(tab, params, build);
        original.call(stream, shared);
    }
}
