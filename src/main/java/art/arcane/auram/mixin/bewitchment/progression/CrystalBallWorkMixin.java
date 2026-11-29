package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedAdaptations;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.block.CrystalBallBlock", remap = false)
abstract class CrystalBallWorkMixin {
    @WrapOperation(method = "m_6227_", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;m_188503_(I)I"))
    private int auram$advanceOmen(RandomSource random, int bound, Operation<Integer> sample,
                                 @Local(argsOnly = true) Player player) {
        int original = sample.call(random, bound);
        return bound == 120000 ? WickedAdaptations.reducedWait(player, original) : original;
    }

    @Inject(method = "m_6227_", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lmoriyashiine/bewitchment/api/component/FortuneComponent;setFortune(Lmoriyashiine/bewitchment/api/registry/Fortune$Instance;)V"))
    private void auram$fortuneAssigned(BlockState state, Level level, BlockPos pos, Player player,
                                       InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> result) {
        WickedProgress.work(player, "signs/fortune", 14, 1, 24);
    }

    @WrapOperation(method = "m_6227_", at = @At(value = "INVOKE",
            target = "Lmoriyashiine/bewitchment/common/misc/BWUtil;addItemToInventoryAndConsume(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"))
    private void auram$scried(Player player, InteractionHand hand, ItemStack output, Operation<Void> give) {
        var tag = output.getTag();
        give.call(player, hand, output);
        if (tag != null && tag.getBoolean("UsedForScrying") && !tag.getBoolean("Failed") && tag.contains("LocationPos")) {
            WickedProgress.work(player, "signs/scry", 16, 1, 24);
        }
    }
}
