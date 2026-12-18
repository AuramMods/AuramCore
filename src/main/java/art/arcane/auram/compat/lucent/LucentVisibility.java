package art.arcane.auram.compat.lucent;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lucent's visibility test for one light source, with the cheap checks first. Lucent keeps a source when the eye ray
 * to it misses every block, when the player is within 24 blocks of the entity, or when the source has sky light
 * above 8. Either of the last two makes the ray irrelevant, so the ray is traced only when both fail. Every check
 * uses the same positions, thresholds and ray as Lucent 1.5.5.
 */
public final class LucentVisibility {
    private LucentVisibility() {}

    /**
     * @param level     Lucent's {@code level()}
     * @param playerPos Lucent's {@code playerPos()}, the client player's feet
     * @param entity    the entity that owns the source
     * @param player    the player Lucent captured for this entity
     * @param source    the source after {@code VecTransformer.applyForEntity(entity)}
     */
    public static boolean visible(Level level, Vec3 playerPos, Entity entity, Player player, Vec3 source) {
        if (playerPos.distanceTo(entity.position()) < 24.0D) return true;
        if (level.getBrightness(LightLayer.SKY, BlockPos.containing(source)) > 8) return true;
        Vec3 eye = playerPos.add(0.0D, player.getEyeHeight(), 0.0D);
        return level.clip(new ClipContext(eye, source, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity))
                .getType() == HitResult.Type.MISS;
    }
}
