package art.arcane.auram.mixin.mowziesmobs;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.bobmowzie.mowziesmobs.server.entity.naga.EntityNaga$WanderGoal", remap = false)
public abstract class NagaWanderMixin {
    @Unique private Mob auram$naga;
    @Unique private long auram$retryAfter;
    @Unique private long auram$groundProbeAfter;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$rememberMob(@Coerce Mob naga, CallbackInfo ci) {
        auram$naga = naga;
    }

    @Inject(method = {"canUse", "m_8036_"}, at = @At("HEAD"), cancellable = true)
    private void auram$spaceIdleStarts(CallbackInfoReturnable<Boolean> cir) {
        if (auram$naga.level().getGameTime() < auram$retryAfter) cir.setReturnValue(false);
    }

    @Inject(method = {"start", "m_8056_"}, at = @At("HEAD"))
    private void auram$startWander(CallbackInfo ci) {
        long now = auram$naga.level().getGameTime();
        auram$retryAfter = now + 8 + (auram$naga.getId() & 7);
        auram$groundProbeAfter = now + 2 + (auram$naga.getId() & 3);
    }

    // While flying over a gap, the original goal samples a destination every goal tick.
    @Inject(method = {"tick", "m_8037_"}, at = @At(value = "INVOKE", target =
            "Lcom/bobmowzie/mowziesmobs/server/entity/naga/EntityNaga$WanderGoal;getRandomLocation()Lnet/minecraft/world/phys/Vec3;"), cancellable = true)
    private void auram$spaceGroundSearches(CallbackInfo ci) {
        long now = auram$naga.level().getGameTime();
        if (now < auram$groundProbeAfter) ci.cancel();
        else auram$groundProbeAfter = now + 4 + (auram$naga.getId() & 3);
    }

    @WrapOperation(method = {"tick", "m_8037_"}, at = @At(value = "INVOKE", remap = true, target =
            "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;moveTo(Lnet/minecraft/world/level/pathfinder/Path;D)Z"))
    private boolean auram$retainActivePath(PathNavigation navigation, Path replacement, double speed, Operation<Boolean> move) {
        if ((replacement == null || replacement.isDone()) && !navigation.isDone()) return false;
        return move.call(navigation, replacement, speed);
    }
}
