package art.arcane.auram.mixin.adventuring;

import art.arcane.auram.compat.terramity.AdventuringProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "net.mcreator.terramity.procedures.WarpPipeEntityWalksOnTheBlockProcedure",
        "net.mcreator.terramity.procedures.BlackWarpPipeTeleportProcedure",
        "net.mcreator.terramity.procedures.OnewayWarpPipeTeleportProcedure"
}, remap = false)
public abstract class WarpPipeReceiptMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/Entity;teleportTo(DDD)V", remap = true))
    private static void auram$proveWarpPipeTravel(Entity entity, double x, double y, double z, Operation<Void> original) {
        var start = entity.position();
        original.call(entity, x, y, z);
        if (entity instanceof ServerPlayer player && start.distanceToSqr(entity.position()) >= 1)
            AdventuringProgress.work(player, "travel/warp_pipe", 12, "pipe_travel", 1, 12);
    }
}
