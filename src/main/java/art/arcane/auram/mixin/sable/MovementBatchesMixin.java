package art.arcane.auram.mixin.sable;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

import java.util.Map;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.system.SubLevelTrackingSystem", remap = false)
abstract class MovementBatchesMixin {
    @Unique private static final Object2ObjectOpenHashMap<?, ?> auram$emptyMovementBatch = new Object2ObjectOpenHashMap<>(0);

    @Redirect(method = "sendMovementUpdates", at = @At(value = "NEW",
            target = "()Lit/unimi/dsi/fastutil/objects/Object2ObjectOpenHashMap;"), require = 1)
    private Object2ObjectOpenHashMap<?, ?> auram$startEmptyBatch() {
        return auram$emptyMovementBatch;
    }

    // The first map load after a tracker resolves is the receiver of computeIfAbsent.
    // Replace the local here so all later recipients and packet sends see the same map.
    @ModifyVariable(method = "sendMovementUpdates", ordinal = 0, at = @At(value = "LOAD", ordinal = 0),
            slice = @Slice(from = @At(value = "INVOKE", ordinal = 0, target =
                    "Ldev/ryanhcode/sable/sublevel/system/SubLevelTrackingSystem;getLevelPlayer(Ljava/util/UUID;)Lnet/minecraft/server/level/ServerPlayer;"),
                    to = @At(value = "INVOKE", target =
                            "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;")), require = 1)
    private Map<?, ?> auram$allocateRecipientBatch(Map<?, ?> batch) {
        return batch == auram$emptyMovementBatch ? new Object2ObjectOpenHashMap<>() : batch;
    }
}
