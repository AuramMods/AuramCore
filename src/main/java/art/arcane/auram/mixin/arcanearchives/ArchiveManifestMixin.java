package art.arcane.auram.mixin.arcanearchives;

import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import com.aranaira.arcanearchives.manifest.ManifestContents;
import com.aranaira.arcanearchives.manifest.ManifestSync;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ManifestSync.class)
abstract class ArchiveManifestMixin {
    @Inject(method = "sendSnapshot", remap = false, at = @At("TAIL"))
    private static void auram$catalogued(ServerPlayer player, int menuId, List<ManifestContents.Row> rows, CallbackInfo ci) {
        if (!rows.isEmpty() && menuId == player.containerMenu.containerId) ArchiveProgress.catalogued(player);
    }
}
