package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.ThaumicSightClient;
import com.leclowndu93150.thaumaturge.api.items.GogglesAccess;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GogglesAccess.class, remap = false)
abstract class AdaptGogglesAccessMixin {
    @Inject(method = "wearsRevealingGear", at = @At("RETURN"), cancellable = true)
    private static void auram$revealForThaumaturge(LivingEntity entity, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValueZ() && ThaumicSightClient.revealsFor(entity)) result.setReturnValue(true);
    }
}
