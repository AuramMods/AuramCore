package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.stal111.forbidden_arcanus.common.block.entity.clibano.ClibanoMainBlockEntity;
import com.stal111.forbidden_arcanus.common.inventory.clibano.ClibanoResultSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = ClibanoResultSlot.class, remap = false)
abstract class ClibanoResultMixin {
    @Shadow @Final private Player player;
    @Shadow @Final private ClibanoMainBlockEntity blockEntity;
    @Shadow private int removeCount;

    @WrapMethod(method = "checkTakeAchievements", remap = true)
    private void arcane$collected(ItemStack output, Operation<Void> original) {
        boolean removed = removeCount > 0 && !output.isEmpty();
        original.call(output);
        if (removed) {
            ArcaneProgress.establishOwner(blockEntity, player);
            ArcaneProgress.work(player, "clibano/work", 11, "clibano", 0, 0);
            ArcaneProgress.work(player, "clibano/collect", 8, "clibano_take", 1, 16);
        }
    }
}
