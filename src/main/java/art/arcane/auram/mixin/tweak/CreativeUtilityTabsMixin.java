package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.creative.CreativeSidebarScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.client.gui.CreativeTabsScreenPage;
import net.minecraftforge.common.CreativeModeTabRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = CreativeTabsScreenPage.class, remap = false)
abstract class CreativeUtilityTabsMixin {
    @Inject(method = "getVisibleTabs", at = @At("HEAD"), cancellable = true)
    private void auram$pinnedTabs(CallbackInfoReturnable<List<CreativeModeTab>> cir) {
        if (Minecraft.getInstance().screen instanceof CreativeModeInventoryScreen screen
                && screen.getCurrentPage() == (Object)this && CreativeSidebarScreen.of(screen) != null) {
            cir.setReturnValue(CreativeModeTabRegistry.getDefaultTabs().stream().filter(CreativeModeTab::shouldDisplay).toList());
        }
    }
}
