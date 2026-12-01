package art.arcane.auram.mixin.clientmodel;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.resources.model.ModelResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Pseudo
@Mixin(targets = "com.refinedmods.refinedstorage.setup.ClientSetup", remap = false)
abstract class RefinedStorageCoverModelsMixin {
    @WrapOperation(method = "onModelBake", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object auram$avoidBakingProceduralCoverBase(Map<?, ?> models, Object key,
                                                              Operation<Object> original) {
        // The two cover item factories entirely replace the incoming model with procedural geometry.
        if (key instanceof ModelResourceLocation model && model.getNamespace().equals("refinedstorage")
                && model.getVariant().equals("inventory")
                && (model.getPath().equals("cover") || model.getPath().equals("hollow_cover"))) {
            return null;
        }
        return original.call(models, key);
    }
}
