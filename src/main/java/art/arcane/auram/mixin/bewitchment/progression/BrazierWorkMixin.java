package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.block.entity.BrazierBlockEntity", remap = false)
abstract class BrazierWorkMixin {
    @Inject(method = "onUse", at = @At(value = "INVOKE", ordinal = 2,
            target = "Lmoriyashiine/bewitchment/common/block/entity/BrazierBlockEntity;syncBrazier()V"))
    private void auram$curseLit(Level level, BlockPos pos, Player player, InteractionHand hand, CallbackInfo callback) {
        WickedProgress.rememberCast((BlockEntity) (Object) this, player, "curse");
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lmoriyashiine/bewitchment/api/component/CursesComponent;addCurse(Lmoriyashiine/bewitchment/api/registry/Curse$Instance;)V"))
    private static void auram$curseApplied(Level level, BlockPos pos, BlockState state, @Coerce Object brazier,
                                          CallbackInfo callback) {
        if (brazier instanceof BlockEntity tile) {
            WickedProgress.curse(tile);
        }
    }
}
