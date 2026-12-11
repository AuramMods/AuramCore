package art.arcane.auram.mixin.sable;

import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.server.level.ServerLevel;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.system.ticket.PhysicsChunkTicketManager", remap = false)
abstract class PhysicsChunkTicketsMixin {
    // Both expiry passes have run. The rest only visits arbitrary objects and loaded sublevels.
    @Inject(method = "update", at = @At(value = "NEW", target = "it/unimi/dsi/fastutil/longs/LongOpenHashSet"), cancellable = true)
    private void auram$skipEmptyTicketScan(ServerLevel level, ServerSubLevelContainer container,
            SubLevelPhysicsSystem system, PhysicsPipeline pipeline, double timeStep, CallbackInfo ci) {
        if (container.getAllSubLevels().isEmpty() && system.getArbitraryObjects() instanceof java.util.Collection<?> objects && objects.isEmpty()) ci.cancel();
    }
}
