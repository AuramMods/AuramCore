package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.creative.CreativeSidebar;
import art.arcane.auram.client.creative.CreativeSidebarScreen;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeSidebarMixin implements CreativeSidebarScreen {
    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private EditBox searchBox;
    @Shadow private boolean hasClickedOutside;
    @Shadow private void selectTab(CreativeModeTab tab) { throw new AssertionError(); }
    @Unique private CreativeSidebar auram$bar;
    @Unique private boolean auram$buildingPage;
    @Unique private boolean auram$useGrid;

    @Override public CreativeSidebar auram$sidebar() { return auram$buildingPage ? null : auram$bar; }

    @Inject(method = "init", at = @At("HEAD"))
    private void auram$beginPage(CallbackInfo ci) { auram$buildingPage = true; }

    @ModifyExpressionValue(method = "init", at = @At(value = "INVOKE", remap = false,
        target = "Lnet/minecraftforge/common/CreativeModeTabRegistry;getSortedCreativeModeTabs()Ljava/util/List;"))
    private List<CreativeModeTab> auram$onePage(List<CreativeModeTab> tabs) {
        CreativeModeInventoryScreen screen = (CreativeModeInventoryScreen)(Object)this;
        auram$useGrid = screen.getGuiLeft() >= 54;
        if (!auram$useGrid) return tabs;
        // Seed a real page so Forge can restore the selected category and supply getDefaultTab().
        return List.of(tabs.contains(selectedTab) ? selectedTab : CreativeModeTabs.getDefaultTab());
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void auram$finishPage(CallbackInfo ci) {
        auram$buildingPage = false;
        if (!auram$useGrid) { auram$bar = null; return; }
        if (auram$bar == null) auram$bar = new CreativeSidebar((CreativeModeInventoryScreen)(Object)this,
            () -> selectedTab, () -> searchBox.getValue(), this::selectTab);
        else auram$bar.resetTabs();
    }

    @ModifyExpressionValue(method = "tryRefreshInvalidatedTabs", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/CreativeModeTabs;tryRebuildTabContents(Lnet/minecraft/world/flag/FeatureFlagSet;ZLnet/minecraft/core/HolderLookup$Provider;)Z"))
    private boolean auram$refreshMembership(boolean rebuilt) {
        if (rebuilt && auram$bar != null) auram$bar.resetTabs();
        return rebuilt;
    }

    @Inject(method = "refreshSearchResults", at = @At("RETURN"))
    private void auram$searchResultsChanged(CallbackInfo ci) {
        if (auram$bar != null) auram$bar.creativeChanged();
    }

    @Inject(method = "containerTick", at = @At("RETURN"))
    private void auram$tickSearch(CallbackInfo ci) {
        if (auram$bar != null) auram$bar.search().tick();
    }

    @Inject(method = "hasClickedOutside", at = @At("HEAD"), cancellable = true)
    private void auram$insideControls(double x, double y, int left, int top, int button, CallbackInfoReturnable<Boolean> cir) {
        if (auram$bar != null && (auram$bar.overControls(x, y) || auram$bar.overGrid(x, y))) {
            hasClickedOutside = false;
            cir.setReturnValue(false);
        }
    }
}
