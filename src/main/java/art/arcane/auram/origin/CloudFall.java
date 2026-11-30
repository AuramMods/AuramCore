package art.arcane.auram.origin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

final class CloudFall {
    private CloudFall() {}

    static void tick(ServerPlayer player) {
        if (OriginSpawn.AETHER.in(player.level()) && belowIslands(player) && cloud(player)) killInVoid(player);
    }

    static boolean preventTravel(Entity entity, ResourceKey<Level> destination) {
        if (!OriginSpawn.AETHER.in(entity.level()) || entity.level().dimension().equals(destination)
                || ZeroDimension.key().equals(destination)) return false;
        if (entity instanceof ServerPlayer player && cloud(player) && (belowIslands(player) || !player.isAlive())) {
            killInVoid(player);
            return true;
        }
        if (belowIslands(entity)) {
            // Aether sends passengers separately after transferring a falling vehicle.
            for (Entity passenger : entity.getIndirectPassengers()) {
                if (passenger instanceof ServerPlayer player && cloud(player)) killInVoid(player);
            }
        }
        return false;
    }

    private static boolean cloud(ServerPlayer player) {
        return OriginApi.currentOrigin(player).filter(OriginApi.CLOUD::equals).isPresent();
    }

    private static boolean belowIslands(Entity entity) {
        return entity.getY() <= entity.level().getMinBuildHeight();
    }

    private static void killInVoid(ServerPlayer player) {
        if (player.isAlive()) player.hurt(player.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
    }
}
