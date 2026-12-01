package art.arcane.auram.mixin.clientmodel;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(targets = {"com.teamabnormals.environmental.client.model.SlabfishBucketModel",
        "com.teamabnormals.atmospheric.client.model.TetraBucketModel"}, remap = false)
abstract class AnimalBucketModelPathsMixin {
    @ModifyConstant(method = "<init>", require = 1, constant = {
            @Constant(stringValue = "models/item/slabfish_bucket/swamp"),
            @Constant(stringValue = "models/item/tetra_bucket/neon_tetra_bucket")
    })
    private String auram$useRegisteredModelId(String path) {
        return path.substring("models/".length());
    }
}
