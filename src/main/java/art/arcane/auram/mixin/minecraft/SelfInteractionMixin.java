package art.arcane.auram.mixin.minecraft;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The server disconnects a player who attacks themself. Shoulder Surfing's crosshair can land on a spectator's own body. */
@Mixin(MultiPlayerGameMode.class)
public abstract class SelfInteractionMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void auram$skipSelfAttack(Player player, Entity target, CallbackInfo callback) {
        if (target == minecraft.player) callback.cancel();
    }

    @Inject(method = {"interact", "interactAt"}, at = @At("HEAD"), cancellable = true)
    private void auram$skipSelfInteraction(CallbackInfoReturnable<InteractionResult> result, @Local(argsOnly = true) Entity target) {
        if (target == minecraft.player) result.setReturnValue(InteractionResult.PASS);
    }
}
