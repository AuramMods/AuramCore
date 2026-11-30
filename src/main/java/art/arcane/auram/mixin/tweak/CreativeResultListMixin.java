package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.search.CreativeResultList;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen.ItemPickerMenu;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemPickerMenu.class)
abstract class CreativeResultListMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;create()Lnet/minecraft/core/NonNullList;"))
    private NonNullList<ItemStack> auram$createBulkClearableResults() {
        return new CreativeResultList<>();
    }
}
