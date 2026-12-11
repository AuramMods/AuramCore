package art.arcane.auram.smoke.mixin;

import art.arcane.auram.smoke.NagaWanderSmoke;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.bobmowzie.mowziesmobs.server.entity.naga.EntityNaga$WanderGoal", remap = false)
abstract class NagaDestinationProbe {
    @Shadow private boolean seesGround;

    @Inject(method = "getRandomLocation", at = @At("HEAD"), cancellable = true)
    private void auramSmoke$destination(CallbackInfoReturnable<Vec3> result) {
        if (NagaWanderSmoke.active) {
            NagaWanderSmoke.searches++;
            seesGround = NagaWanderSmoke.destination != null;
            result.setReturnValue(NagaWanderSmoke.destination);
        }
    }
}
