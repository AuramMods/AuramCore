package art.arcane.auram.mixin.clientmodel;

import art.arcane.auram.compat.StartupAssetRepairs;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.io.InputStream;
import java.util.Map;

@Pseudo
@Mixin(targets = "org.orecruncher.dsurround.lib.resources.ClientResourceFinder", remap = false)
abstract class DynamicSurroundingsSoundAssetsMixin {
    @WrapOperation(method = "find", at = @At(value = "INVOKE",
            target = "Ljava/io/InputStream;readAllBytes()[B"))
    private byte[] auram$fixSentrySoundDefinitions(InputStream input, Operation<byte[]> original,
                                                  @Local Map.Entry<ResourceLocation, ?> resource) {
        return StartupAssetRepairs.repairSentry(resource.getKey(), original.call(input));
    }
}
