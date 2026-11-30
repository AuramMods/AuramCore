package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.entity.WitchPet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WitchPet.class)
abstract class WitchPetMixin {
    @Inject(method = "mobInteract", at = @At(value = "INVOKE",
            target = "Lart/arcane/witchery/entity/WitchPet;tame(Lnet/minecraft/world/entity/player/Player;)V", shift = At.Shift.AFTER))
    private void auram$recordPet(Player actor, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (actor instanceof ServerPlayer player) WitcheryProgress.tamedPet(player);
    }
}
