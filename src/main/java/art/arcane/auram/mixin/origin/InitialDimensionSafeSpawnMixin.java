package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.OriginHome;
import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.pancake.initial_dimension.SafeTeleportHandler", remap = false)
abstract class InitialDimensionSafeSpawnMixin {
    @Inject(method = "onPlayerRespawn", at = @At("HEAD"), cancellable = true)
    private static void auram$keepOriginSpawn(PlayerEvent.PlayerRespawnEvent event, CallbackInfo ci) {
        if (!event.isEndConquered()) auram$keepManagedSpawn(event, ci);
    }

    @Inject(method = "onPlayerLoggedIn", at = @At("HEAD"), cancellable = true)
    private static void auram$keepOriginLogin(PlayerEvent.PlayerLoggedInEvent event, CallbackInfo ci) {
        auram$keepManagedSpawn(event, ci);
    }

    @Unique
    private static void auram$keepManagedSpawn(PlayerEvent event, CallbackInfo ci) {
        // A worker started in Zero can otherwise move the same player after they enter their origin.
        if (event.getEntity() instanceof ServerPlayer player
                && (ZeroDimension.contains(player.level()) || OriginHome.deathFallbackLevel(player) != null)) ci.cancel();
    }
}
