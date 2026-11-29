package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.api.block.WitchAltarBlock", remap = false)
abstract class WitchAltarWorkMixin {
    @WrapOperation(method = "m_6227_", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/level/Level;m_46597_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean auram$commission(Level level, BlockPos pos, BlockState state, Operation<Boolean> place,
                                     @Local(argsOnly = true) Player player) {
        boolean placed = place.call(level, pos, state);
        if (placed) WickedProgress.work(player, "hedge/altar", 13, 0, 0);
        return placed;
    }
}
