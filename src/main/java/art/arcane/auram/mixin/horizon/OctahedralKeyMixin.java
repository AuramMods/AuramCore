package art.arcane.auram.mixin.horizon;

import art.arcane.auram.client.horizon.OctahedralVariants;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ImpostorKey.class, remap = false)
abstract class OctahedralKeyMixin {
    @Unique private static final OctahedralVariants auram$variants = new OctahedralVariants();

    @WrapMethod(method = "octahedral(Lfr/clixmods/livinghorizon/render/impostor/ImpostorKey;IZZ)Lfr/clixmods/livinghorizon/render/impostor/ImpostorKey;")
    private static ImpostorKey auram$reuseVariant(ImpostorKey base, int grid, boolean shader, boolean normals,
                                                  Operation<ImpostorKey> original) {
        return auram$variants.resolve(base, grid, shader, normals, original);
    }

    @Inject(method = "forget", at = @At("RETURN"))
    private static void auram$forgetVariant(ImpostorKey key, CallbackInfo ci) {
        auram$variants.forget(key);
    }

    @Inject(method = "forgetAll", at = @At("RETURN"))
    private static void auram$clearVariants(CallbackInfo ci) {
        auram$variants.clear();
    }
}
