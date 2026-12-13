package art.arcane.auram.mixin.bewitchment;

import com.bawnorton.mixinsquared.TargetHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = BlockBehaviour.BlockStateBase.class, priority = 1500)
abstract class SaltNeighborMixin {
    private static final String BEWITCHMENT = "moriyashiine.bewitchment.mixin.AbstractBlockStateMixin";
    @Unique private static final ThreadLocal<BlockPos.MutableBlockPos> auram$saltNeighbor =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    @TargetHandler(mixin = BEWITCHMENT, name = "getCollisionShape")
    @Redirect(method = "@MixinSquared:Handler", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"), require = 1)
    private BlockPos auram$passOriginToNeighborRead(BlockPos pos) {
        return pos;
    }

    @TargetHandler(mixin = BEWITCHMENT, name = "getCollisionShape")
    @Redirect(method = "@MixinSquared:Handler", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/BlockGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"), require = 1)
    private BlockState auram$readBelow(BlockGetter view, BlockPos pos) {
        // Mixin resolves class literals on the dedicated server even in client-only branches.
        if (!(view instanceof Level level)
                || (level.isClientSide() ? !level.getClass().getName().equals("net.minecraft.client.multiplayer.ClientLevel")
                                        : level.getClass() != ServerLevel.class)
                || (pos.getClass() != BlockPos.class && pos.getClass() != BlockPos.MutableBlockPos.class)) {
            return view.getBlockState(pos.below());
        }
        BlockPos.MutableBlockPos scratch = auram$saltNeighbor.get();
        if (scratch == null) return view.getBlockState(pos.below());
        auram$saltNeighbor.set(null);
        try {
            return view.getBlockState(scratch.setWithOffset(pos, 0, -1, 0));
        } finally {
            auram$saltNeighbor.set(scratch);
        }
    }
}
