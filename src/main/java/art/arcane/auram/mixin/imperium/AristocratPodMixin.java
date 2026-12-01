package art.arcane.auram.mixin.imperium;

import art.arcane.auram.origin.AristocratProgress;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "art.arcane.imperium.edit.RohPodPlacement", remap = false)
abstract class AristocratPodMixin {
    // The Forge runtime uses the SRG name in Imperium's job bytecode.
    @WrapOperation(method = "tickWithRules", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;m_7731_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
            remap = false))
    private boolean auram$countPodBlock(ServerLevel level, BlockPos pos, BlockState target, int flags,
                                         Operation<Boolean> write, @Local ServerPlayer player,
                                         @Local(ordinal = 0) BlockState previous) {
        boolean changed = write.call(level, pos, target, flags);
        if (changed && !previous.is(target.getBlock())) {
            AristocratProgress.rohEdit(player, !target.isAir(), !previous.isAir());
        }
        return changed;
    }
}
