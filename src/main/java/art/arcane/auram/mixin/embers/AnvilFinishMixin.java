package art.arcane.auram.mixin.embers;

import art.arcane.auram.compat.embers.EmbersProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rekindled.embers.block.DawnstoneAnvilBlock;
import com.rekindled.embers.blockentity.DawnstoneAnvilBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DawnstoneAnvilBlock.class)
public class AnvilFinishMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE", remap = false,
            target = "Lcom/rekindled/embers/blockentity/DawnstoneAnvilBlockEntity;onHit()Z"))
    private boolean auram$finishedByHand(DawnstoneAnvilBlockEntity anvil, Operation<Boolean> original,
                                          BlockState state, Level level, BlockPos pos, Player actor) {
        boolean hadTool = !anvil.inventory.getStackInSlot(0).isEmpty();
        boolean hit = original.call(anvil);
        if (hit && hadTool && anvil.inventory.getStackInSlot(0).isEmpty() && actor instanceof ServerPlayer player) {
            EmbersProgress.finishedAnvil(player, anvil.cachedRecipe);
        }
        return hit;
    }
}
