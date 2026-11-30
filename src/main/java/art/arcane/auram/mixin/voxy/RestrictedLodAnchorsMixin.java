package art.arcane.auram.mixin.voxy;

import art.arcane.auram.map.DimensionMapPolicy;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

@Pseudo
@Mixin(targets = "me.cortex.voxy.server.ServerLodGenerator", remap = false)
abstract class RestrictedLodAnchorsMixin {
    @WrapOperation(method = "collectAnchors", at = @At(value = "INVOKE", target = "Ljava/util/Set;contains(Ljava/lang/Object;)Z"))
    private boolean auram$skipRestrictedLevel(Set<?> unloaded, Object candidate, Operation<Boolean> contains) {
        // Neo-Voxy's existing unloaded-level check also skips its player and spawn anchors.
        return candidate instanceof ServerLevel level && DimensionMapPolicy.blocked(level)
                || contains.call(unloaded, candidate);
    }
}
