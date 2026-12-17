package art.arcane.auram.mixin.adapt;

import art.arcane.auram.chronos.NavigationCensus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Pseudo
@Mixin(targets = "art.arcane.adapt.mod.event.entity.AiHooks", remap = false)
abstract class ChronosCancellation {
    @Inject(method = "pathfinding", at = @At("HEAD"), require = 0)
    private static void auram$start(Mob mob, Set<BlockPos> targets, CallbackInfoReturnable<Boolean> callback) {
        var request = NavigationCensus.active();
        if (request != null) request.beginEvent();
    }

    @Inject(method = "pathfinding", at = @At("RETURN"), require = 0)
    private static void auram$cancelled(Mob mob, Set<BlockPos> targets, CallbackInfoReturnable<Boolean> callback) {
        var request = NavigationCensus.active();
        if (request == null) return;
        request.endEvent();
        if (callback.getReturnValueZ()) request.cancel(mob);
    }
}
