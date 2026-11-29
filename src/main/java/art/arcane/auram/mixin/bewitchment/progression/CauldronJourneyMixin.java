package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.packet.CauldronTeleportPacket$Receiver", remap = false)
abstract class CauldronJourneyMixin {
    @WrapOperation(method = "lambda$receive$0", at = @At(value = "INVOKE",
            target = "Lmoriyashiine/bewitchment/common/misc/BWUtil;teleport(Lnet/minecraft/world/entity/Entity;DDDZ)V"))
    private static void auram$travel(Entity passenger, double x, double y, double z, boolean velocity, Operation<Void> teleport) {
        var previous = passenger.position();
        teleport.call(passenger, x, y, z, velocity);
        if (passenger instanceof LivingEntity caster && previous.distanceToSqr(passenger.position()) > 1) {
            WickedProgress.work(caster, "brew/transit", 20, 1, 24);
        }
    }
}
