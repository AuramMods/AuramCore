package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneFlightCounters;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stal111.forbidden_arcanus.event.TickListener;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.valhelsia.valhelsia_core.api.common.counter.capability.CounterCapability;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TickListener.class, remap = false)
abstract class FlightExpiryMixin {
    @WrapOperation(method = "lambda$onPlayerTick$0", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/world/entity/player/Abilities;mayfly:Z", remap = true))
    private static void arcane$ownedFlight(Abilities abilities, boolean mayFly, Operation<Void> original,
                                            Player player, CounterCapability counter) {
        var data = player.getPersistentData();
        if (mayFly) {
            data.putBoolean(ArcaneFlightCounters.ORB_GRANTED_FLIGHT, true);
            original.call(abilities, true);
        } else if (data.getBoolean(ArcaneFlightCounters.ORB_GRANTED_FLIGHT)) {
            data.remove(ArcaneFlightCounters.ORB_GRANTED_FLIGHT);
            original.call(abilities, false);
        }
    }

    @WrapOperation(method = "lambda$onPlayerTick$0", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/world/entity/player/Abilities;flying:Z", remap = true))
    private static void arcane$ownedFlying(Abilities abilities, boolean flying, Operation<Void> original) {
        if (!abilities.mayfly) original.call(abilities, flying);
    }
}
