package art.arcane.auram.mixin.books;

import art.arcane.auram.books.BookHand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.WrittenBookItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class BookOpenPacketMixin {
    @Inject(method = "openItemGui", at = @At("HEAD"), cancellable = true)
    private void auram$resolveCarriedSignedBook(ItemStack stack, InteractionHand hand, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (hand == InteractionHand.MAIN_HAND && stack.is(Items.WRITTEN_BOOK)
                && BookHand.current(player.getInventory()) == stack) {
            WrittenBookItem.resolveBookComponents(stack, player.createCommandSourceStack(), player);
            // The vanilla packet expects the book to still be selected when it arrives.
            ci.cancel();
        }
    }
}
