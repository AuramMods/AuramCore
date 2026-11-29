package art.arcane.auram.mixin.drugs;

import art.arcane.auram.compat.drugs.DrugsAdaptations;
import art.arcane.auram.compat.drugs.DrugsProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import ivorius.psychedelicraft.block.entity.RiftJarBlockEntity;
import ivorius.psychedelicraft.entity.RealityRiftEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RiftJarBlockEntity.class)
abstract class RiftJarMixin {
    @WrapOperation(method = "collect", remap = false, at = @At(value = "INVOKE",
            target = "Livorius/psychedelicraft/entity/RealityRiftEntity;takeFromRift(F)F", remap = false))
    private float auram$captured(RealityRiftEntity rift, float nativeRate, Operation<Float> original) {
        if (rift.isCritical()) return original.call(rift, nativeRate);
        var jar = (RiftJarBlockEntity) (Object) this;
        var owner = DrugsProgress.operator(jar);
        float rate = nativeRate * (1 + DrugsAdaptations.benefit(owner, DrugsAdaptations.Perk.RIFT) / 100F);
        float captured = original.call(rift, rate);
        if (owner != null) DrugsProgress.captured(owner, captured);
        return captured;
    }
}
