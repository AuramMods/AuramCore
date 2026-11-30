package art.arcane.auram.mixin.books;

import art.arcane.auram.books.BookHand;
import art.arcane.auram.books.BookLibraryNetwork;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
public abstract class BookSelectedItemMixin {
    @Inject(method = "getSelected", at = @At("HEAD"), cancellable = true)
    private void auram$readBookHand(CallbackInfoReturnable<ItemStack> cir) {
        ItemStack book = BookHand.current((Inventory) (Object) this);
        if (book != null) cir.setReturnValue(book);
    }

    @Inject(method = "setItem", at = @At("RETURN"))
    private void auram$archiveReceivedBook(int index, ItemStack stack, CallbackInfo ci) {
        var inventory = (Inventory) (Object) this;
        if (index >= 0 && index < inventory.getContainerSize() && inventory.getItem(index) == stack) {
            BookLibraryNetwork.captureInventoryBook(inventory.player, stack);
        }
    }
}
