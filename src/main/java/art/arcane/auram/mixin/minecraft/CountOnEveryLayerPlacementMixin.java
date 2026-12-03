package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.WorldgenToggles;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.placement.CountOnEveryLayerPlacement;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CountOnEveryLayerPlacement.class)
public abstract class CountOnEveryLayerPlacementMixin {
    @Inject(method = "findOnGroundYPosition", at = @At("HEAD"))
    private static void auram$resolveColumn(PlacementContext context, int x, int y, int z, int layer,
                                           CallbackInfoReturnable<Integer> result,
                                           @Share("auram$columnChunk") LocalRef<ChunkAccess> column) {
        if (WorldgenToggles.directLayerScan && context.getClass() == PlacementContext.class
                && context.getLevel().getClass() == WorldGenRegion.class) {
            column.set(context.getLevel().getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)));
        }
    }

    @WrapOperation(method = "findOnGroundYPosition", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/levelgen/placement/PlacementContext;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState auram$readColumn(PlacementContext context, BlockPos pos, Operation<BlockState> original,
                                              @Share("auram$columnChunk") LocalRef<ChunkAccess> column) {
        ChunkAccess chunk = column.get();
        return chunk == null ? original.call(context, pos) : chunk.getBlockState(pos);
    }
}
