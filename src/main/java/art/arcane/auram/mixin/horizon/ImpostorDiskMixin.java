package art.arcane.auram.mixin.horizon;

import art.arcane.auram.client.horizon.ImpostorLibrary;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.OpenOption;
import java.nio.file.Path;

@Pseudo
@Mixin(targets = "fr.clixmods.livinghorizon.render.impostor.ImpostorDisk", remap = false)
abstract class ImpostorDiskMixin {
    // Keep the portable library outside the directory pruned by unpatched clients.
    @ModifyArg(method = "start", at = @At(value = "INVOKE", ordinal = 1, target =
            "Ljava/nio/file/Path;resolve(Ljava/lang/String;)Ljava/nio/file/Path;"), index = 0)
    private static String auram$libraryFolder(String original) {
        return "impostor-library";
    }

    @ModifyReturnValue(method = "fingerprintText", at = @At("RETURN"))
    private static String auram$portableProfile(String original) {
        return ImpostorLibrary.bakeProfile(original);
    }

    @WrapOperation(method = "find", at = @At(value = "INVOKE", target =
            "Ljava/nio/file/Files;writeString(Ljava/nio/file/Path;Ljava/lang/CharSequence;Ljava/nio/charset/Charset;[Ljava/nio/file/OpenOption;)Ljava/nio/file/Path;"))
    private static Path auram$importBeforeDiscovery(Path fingerprint, CharSequence profile, Charset charset,
                                                    OpenOption[] options, Operation<Path> write) throws IOException {
        Path result = write.call(fingerprint, profile, charset, options);
        ImpostorLibrary.importLegacy(fingerprint.getParent(), profile.toString());
        return result;
    }

    @Inject(method = "tidy", at = @At("HEAD"), cancellable = true)
    private static void auram$keepLearnedAppearances(CallbackInfo ci) {
        ci.cancel();
    }
}
