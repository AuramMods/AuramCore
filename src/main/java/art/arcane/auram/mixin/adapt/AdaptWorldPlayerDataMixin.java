package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.engine.world.AdaptPlayer;
import art.arcane.adapt.mod.platform.ModPlatform;
import net.minecraft.world.level.storage.LevelResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.File;
import java.util.UUID;

@Mixin(value = AdaptPlayer.class, remap = false)
abstract class AdaptWorldPlayerDataMixin {
    @Inject(method = "getPlayerDataFile(Ljava/util/UUID;)Ljava/io/File;", at = @At("HEAD"), cancellable = true, require = 1)
    private static void auram$resolveSavedProfile(UUID player, CallbackInfoReturnable<File> callback) {
        var server = ModPlatform.server();
        if (server == null) {
            throw new IllegalStateException("Adapt player data requires an active Minecraft save");
        }

        // Resolve against the owning server's save. Adapt's queue captures the file before dispatching a write.
        callback.setReturnValue(server.getWorldPath(LevelResource.ROOT)
                .resolve("data").resolve("adapt").resolve("players").resolve(player + ".json").toFile());
    }
}
