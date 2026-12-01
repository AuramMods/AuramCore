package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.compat.StartupAssetRepairs;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.FallbackResourceManager;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.InputStream;
import java.util.Optional;

@Mixin(FallbackResourceManager.class)
abstract class StartupAssetRepairMixin {
    @WrapOperation(method = "createResource", at = @At(value = "NEW",
            target = "(Lnet/minecraft/server/packs/PackResources;Lnet/minecraft/server/packs/resources/IoSupplier;Lnet/minecraft/server/packs/resources/IoSupplier;)Lnet/minecraft/server/packs/resources/Resource;"))
    private static Resource auram$repairJson(PackResources pack, IoSupplier<InputStream> source,
                                            IoSupplier<ResourceMetadata> metadata, Operation<Resource> original,
                                            @Local(argsOnly = true) ResourceLocation id) {
        return original.call(pack, StartupAssetRepairs.wrap(id, pack.packId(), source), metadata);
    }

    @WrapOperation(method = "getResourceStack", at = @At(value = "NEW",
            target = "(Lnet/minecraft/server/packs/PackResources;Lnet/minecraft/server/packs/resources/IoSupplier;Lnet/minecraft/server/packs/resources/IoSupplier;)Lnet/minecraft/server/packs/resources/Resource;"))
    private Resource auram$repairStackEntry(PackResources pack, IoSupplier<InputStream> source,
                                           IoSupplier<ResourceMetadata> metadata, Operation<Resource> original,
                                           @Local(argsOnly = true) ResourceLocation id) {
        return original.call(pack, StartupAssetRepairs.wrap(id, pack.packId(), source), metadata);
    }

    @Inject(method = "getResource", at = @At("RETURN"), cancellable = true)
    private void auram$findRenamedTexture(ResourceLocation id, CallbackInfoReturnable<Optional<Resource>> result) {
        if (result.getReturnValue().isPresent()) return;
        var alias = StartupAssetRepairs.textureAlias(id);
        if (alias != null) result.setReturnValue(((FallbackResourceManager) (Object) this).getResource(alias));
    }
}
