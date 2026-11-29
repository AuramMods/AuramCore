package art.arcane.auram.mixin.bloodmagic;

import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wayoftime.bloodmagic.common.block.BlockAltar;
import wayoftime.bloodmagic.common.tile.TileAltar;
import wayoftime.bloodmagic.common.tile.TileInventory;

@Mixin(BlockAltar.class)
abstract class AltarInteractionMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE", remap = false,
            target = "Lwayoftime/bloodmagic/util/Utils;insertItemToTile(Lwayoftime/bloodmagic/common/tile/TileInventory;Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean auram$rememberOffering(TileInventory tile, Player player, Operation<Boolean> original) {
        boolean inserted = original.call(tile, player);
        if (inserted) BloodMagicProgress.supplied(tile, player, 0);
        return inserted;
    }

    @Inject(method = "use", at = @At("RETURN"))
    private void auram$observeAltar(BlockState state, Level level, BlockPos pos, Player player,
                                     InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        if (cir.getReturnValue().consumesAction() && level.getBlockEntity(pos) instanceof TileAltar altar) {
            BloodMagicProgress.touchedAltar(player, altar);
        }
    }
}
