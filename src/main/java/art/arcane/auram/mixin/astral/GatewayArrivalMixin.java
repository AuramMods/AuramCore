package art.arcane.auram.mixin.astral;

import art.arcane.auram.compat.astral.AstralAdaptations;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import hellfirepvp.astralsorcery.common.network.play.PktRequestGatewayTeleport;
import hellfirepvp.astralsorcery.common.util.data.Vector3;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PktRequestGatewayTeleport.class, remap = false)
public abstract class GatewayArrivalMixin {
    @WrapOperation(method = "lambda$handle$0", at = @At(value = "INVOKE",
            target = "Lhellfirepvp/astralsorcery/common/util/EntityUtil;transferEntity(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/resources/ResourceKey;Lhellfirepvp/astralsorcery/common/util/data/Vector3;)Lnet/minecraft/world/entity/Entity;"))
    private static Entity auram$recognizeGatewayTrip(Entity traveler, ResourceKey<Level> destination,
                                                     Vector3 target, Operation<Entity> original) {
        Level departure = traveler.level();
        var position = traveler.position();
        Entity arrival = original.call(traveler, destination, target);
        if (arrival instanceof ServerPlayer player && (player.level() != departure
                || player.position().distanceToSqr(position) > 0.01)) {
            AstralAdaptations.gatewayArrival(player);
        }
        return arrival;
    }
}
