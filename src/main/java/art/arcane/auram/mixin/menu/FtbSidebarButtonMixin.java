package art.arcane.auram.mixin.menu;

import dev.ftb.mods.ftblibrary.sidebar.SidebarButton;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SidebarButton.class, remap = false)
abstract class FtbSidebarButtonMixin {
    @Shadow @Final private ResourceLocation id;

    @Inject(method = "isVisible", at = @At("HEAD"), cancellable = true)
    private void auram$hideInventoryShortcuts(CallbackInfoReturnable<Boolean> result) {
        switch (id.getNamespace()) {
            case "ftblibrary", "ftbteams", "ftbchunks", "ftbquests", "ftbessentials" -> result.setReturnValue(false);
        }
    }
}
