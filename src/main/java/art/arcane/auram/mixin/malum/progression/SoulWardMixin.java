package art.arcane.auram.mixin.malum.progression;

import art.arcane.auram.compat.malum.MalumAdaptations;
import art.arcane.auram.compat.malum.MalumProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.sammy.malum.core.handlers.SoulWardHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SoulWardHandler.class, remap = false)
public class SoulWardMixin {
    @Inject(method = "getSoulWardCooldown(Lnet/minecraft/world/entity/player/Player;)F", at = @At("RETURN"), cancellable = true)
    private static void auram$restoreWard(Player player, CallbackInfoReturnable<Float> cir) {
        if (player instanceof ServerPlayer serverPlayer) {
            cir.setReturnValue(MalumAdaptations.wardRecovery(serverPlayer, cir.getReturnValueF()));
        }
    }

    @WrapMethod(method = "livingHurt")
    private static void auram$observeWard(LivingHurtEvent event, Operation<Void> original) {
        float before = event.getAmount();
        original.call(event);
        if (event.getEntity() instanceof ServerPlayer player && event.getAmount() < before && !event.isCanceled()) {
            MalumProgress.performed(player, MalumProgress.Fieldwork.WARD);
        }
    }
}
