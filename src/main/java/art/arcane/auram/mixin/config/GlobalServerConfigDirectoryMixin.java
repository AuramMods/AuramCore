package art.arcane.auram.mixin.config;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.nio.file.Path;

@Mixin(value = ServerLifecycleHooks.class, remap = false)
abstract class GlobalServerConfigDirectoryMixin {
    // Global Server Config overwrites the path helper. Adjust its result at both callers.
    @ModifyExpressionValue(method = {"handleServerAboutToStart", "handleServerStopped"},
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/server/ServerLifecycleHooks;getServerConfigPath(Lnet/minecraft/server/MinecraftServer;)Ljava/nio/file/Path;"),
            require = 2)
    private static Path auram$groupGlobalServerConfigs(Path path) {
        if (path.equals(FMLPaths.CONFIGDIR.get())) {
            return FMLPaths.getOrCreateGameRelativePath(path.resolve("serverconfig"));
        }
        return path;
    }
}
