package art.arcane.auram.mixin.multipart;

import art.arcane.auram.compat.multipart.MultipartTargeting;
import codechicken.multipart.block.BlockMultipart;
import codechicken.multipart.block.TileMultipart;
import codechicken.multipart.util.PartRayTraceResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Acts on the part the player actually targets; see {@link MultipartTargeting}. */
@Mixin(value = BlockMultipart.class, remap = false)
abstract class BlockMultipartTargetingMixin {
    @Inject(method = "retracePart", at = @At("HEAD"), cancellable = true, require = 1)
    private static void auram$retraceTargetedPart(BlockGetter level, BlockPos pos, Player player,
                                                  CallbackInfoReturnable<PartRayTraceResult> result) {
        result.setReturnValue(MultipartTargeting.retrace(level, pos, player));
    }

    @Inject(method = "getCloneItemStack", at = @At("HEAD"), cancellable = true, require = 1)
    private void auram$cloneTargetedPart(BlockState state, HitResult target, BlockGetter level, BlockPos pos,
                                         Player player, CallbackInfoReturnable<ItemStack> result) {
        TileMultipart tile = BlockMultipart.getTile(level, pos);
        PartRayTraceResult hit = tile == null ? null : MultipartTargeting.fromTarget(tile, pos, target, player);
        if (hit != null) result.setReturnValue(tile.getCloneStack(hit));
    }

    // Without a targeted part CB drops and removes every part in the block, creative included.
    // Keep a shared block intact instead; the client resyncs it.
    @Inject(method = "onDestroyedByPlayer", at = @At("HEAD"), cancellable = true, require = 1)
    private void auram$keepUntargetedParts(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest,
                                           FluidState fluid, CallbackInfoReturnable<Boolean> result) {
        TileMultipart tile = BlockMultipart.getTile(level, pos);
        if (tile != null && tile.getPartList().size() > 1 && BlockMultipart.retracePart(level, pos, player) == null) {
            result.setReturnValue(false);
        }
    }
}
