package art.arcane.auram.mixin.trinkster;

import art.arcane.auram.compat.trinkster.TrinksterAdaptations;
import art.arcane.auram.compat.trinkster.TrinksterProgress;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcjty.fancytrinkets.modules.effects.imp.WarpEffect;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = WarpEffect.class, remap = false)
abstract class WarpPearlMixin {
    @ModifyExpressionValue(method = "lambda$onHotkey$2", at = @At(value = "FIELD",
            target = "Lcom/mcjty/fancytrinkets/modules/effects/imp/WarpEffect;maxdist:I"))
    private int auram$warpRange(int range, @Local(argsOnly = true) ServerPlayer player) {
        if (range <= 0 || !TrinksterProgress.equipped(player, "warp_pearl")) return range;
        int percent = TrinksterAdaptations.benefit(player, TrinksterAdaptations.Perk.WARP);
        return TrinksterAdaptations.scale(range, percent);
    }

    @WrapMethod(method = "safeTeleport")
    private void auram$observedWarp(ServerPlayer player, BlockHitResult target, Operation<Void> original) {
        var before = player.position();
        original.call(player, target);
        if (player.position().distanceToSqr(before) >= 1 && TrinksterProgress.equipped(player, "warp_pearl")) {
            TrinksterProgress.work(player, "effects/warp", 14, "warp", 1, 12);
        }
    }
}
