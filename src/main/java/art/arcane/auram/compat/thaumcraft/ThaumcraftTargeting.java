package art.arcane.auram.compat.thaumcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;

final class ThaumcraftTargeting {
    private ThaumcraftTargeting() {}

    static Entity lookedAtEntity(ServerPlayer player, double range) {
        var eye = player.getEyePosition();
        var end = player.pick(range, 1.0F, false).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(player, eye, end, new AABB(eye, end).inflate(1.0),
                entity -> entity.isPickable() && !entity.isSpectator(), eye.distanceToSqr(end));
        return hit == null ? null : hit.getEntity();
    }
}
