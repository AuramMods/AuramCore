package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.joefoxe.hexerei.tileentity.BookOfShadowsAltarTile;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = BookOfShadowsAltarTile.class, remap = false)
abstract class BookAltarMixin {
    @WrapMethod(method = "interact")
    private int wicken$read(Player player, InteractionHand hand, Operation<Integer> original) {
        var altar = (BookOfShadowsAltarTile) (Object) this;
        ItemStack book = altar.itemHandler.getStackInSlot(0);
        boolean closed = WickenProgress.isGuide(book) && (book.getTag() == null || !book.getTag().getBoolean("opened"));
        int result = original.call(player, hand);
        if (closed && result > 0 && book == altar.itemHandler.getStackInSlot(0)
                && book.getTag() != null && book.getTag().getBoolean("opened")) {
            WickenProgress.work(player, "guide/altar", 8, "guide", 0, 0);
        }
        return result;
    }
}
