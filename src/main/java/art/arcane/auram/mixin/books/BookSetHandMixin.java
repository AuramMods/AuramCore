package art.arcane.auram.mixin.books;

import art.arcane.auram.books.BookHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class BookSetHandMixin {
    @Inject(method = "setItemSlot", at = @At("HEAD"), cancellable = true)
    private void auram$replaceBookHand(EquipmentSlot slot, ItemStack stack, CallbackInfo ci) {
        if (slot == EquipmentSlot.MAINHAND && BookHand.replace(((Player) (Object) this).getInventory(), stack)) {
            ci.cancel();
        }
    }
}
