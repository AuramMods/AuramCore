package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.combat.MissedSwingNetwork;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
abstract class MissedAttackChargeMixin {
    @WrapWithCondition(method = "startAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;resetAttackStrengthTicker()V"))
    private boolean auram$resetChargeOnMiss(LocalPlayer player, @Share("miss") LocalBooleanRef miss) {
        miss.set(MissedSwingNetwork.available(player.connection.getConnection()));
        return !miss.get();
    }

    @WrapOperation(method = "startAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;)V"))
    private void auram$swing(LocalPlayer player, InteractionHand hand, Operation<Void> original,
                             @Share("miss") LocalBooleanRef miss) {
        if (miss.get()) {
            player.swing(hand, false);
            MissedSwingNetwork.send();
        } else {
            original.call(player, hand);
        }
    }
}
