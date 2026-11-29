package art.arcane.auram.mixin.arcanearchives;

import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import com.aranaira.arcanearchives.network.ArchiveNetworks;
import com.aranaira.arcanearchives.network.HiveLetterItem;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(HiveLetterItem.class)
abstract class HiveWorkMixin {
    @Inject(method = "join", remap = false, at = @At("RETURN"))
    private static void auram$joined(Player actor, UUID host, String name, MinecraftServer server,
                                     ArchiveNetworks hive, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) ArchiveProgress.joinedHive(actor, host);
    }
}
