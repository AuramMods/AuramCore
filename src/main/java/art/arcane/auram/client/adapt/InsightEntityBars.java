package art.arcane.auram.client.adapt;

import art.arcane.adapt.api.insight.InsightKind;
import art.arcane.adapt.client.ui.UiCamera;
import art.arcane.adapt.client.ui.UiProjection;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;

/** Client-tracked vitals for compact bars. Adapt continues to provide the expanded readout. */
public final class InsightEntityBars {
    public static final int WIDTH = 50;
    public static final double HEAD_CLEARANCE = 0.65D;
    private static final double RANGE = 24D;

    private final Int2BooleanOpenHashMap lineOfSight = new Int2BooleanOpenHashMap();
    private ClientLevel level;
    private Player viewer;
    private int tick;
    private List<LivingEntity> nearby;

    public boolean update(Minecraft minecraft) {
        if (level != minecraft.level || viewer != minecraft.player
                || viewer != null && tick != viewer.tickCount) {
            level = minecraft.level;
            viewer = minecraft.player;
            tick = viewer == null ? 0 : viewer.tickCount;
            nearby = null;
            lineOfSight.clear();
        }
        return level != null && viewer != null;
    }

    public List<LivingEntity> nearby(UiCamera camera) {
        if (nearby == null) {
            Vec3 origin = new Vec3(camera.x(), camera.y(), camera.z());
            nearby = level.getEntitiesOfClass(LivingEntity.class, new AABB(origin, origin).inflate(RANGE),
                    entity -> entity.distanceToSqr(origin) <= RANGE * RANGE);
        }
        return nearby;
    }

    public LivingEntity target(int id) {
        return level.getEntity(id) instanceof LivingEntity living ? living : null;
    }

    public boolean visible(LivingEntity entity, UiCamera camera, float partialTick, int width, int height,
                           Set<InsightKind> targets) {
        if (entity == null || entity == viewer || entity instanceof ArmorStand || !entity.isAlive()
                || entity.isSpectator() || entity.isInvisible() || !targets.contains(kind(entity))) return false;
        Vec3 position = entity.getPosition(partialTick);
        var head = UiProjection.project(camera, position.x, position.y + entity.getBbHeight() + HEAD_CLEARANCE,
                position.z, width, height);
        return head != null && head.x() >= 0 && head.x() <= width && head.y() >= 0 && head.y() <= height
                && lineOfSight.computeIfAbsent(entity.getId(), (IntPredicate) ignored -> viewer.hasLineOfSight(entity));
    }

    public boolean aimedAt(LivingEntity entity, UiCamera camera, float partialTick) {
        if (entity == null) return false;
        AABB box = entity.getBoundingBox().move(entity.getPosition(partialTick).subtract(entity.position()));
        Vec3 eye = new Vec3(camera.x(), camera.y(), camera.z());
        Vec3 end = eye.add(Vec3.directionFromRotation(camera.pitch(), camera.yaw())
                .scale(eye.distanceTo(box.getCenter()) + box.getSize()));
        Vec3 hit = box.contains(eye) ? eye : box.clip(eye, end).orElse(null);
        return hit != null && level.clip(new ClipContext(eye, hit, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, viewer)).getType() == HitResult.Type.MISS;
    }

    public static InsightKind kind(LivingEntity entity) {
        if (entity instanceof Player) return InsightKind.PLAYER;
        return entity instanceof Enemy ? InsightKind.HOSTILE : InsightKind.PASSIVE;
    }
}
