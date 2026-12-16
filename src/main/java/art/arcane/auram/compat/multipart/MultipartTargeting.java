package art.arcane.auram.compat.multipart;

import codechicken.lib.raytracer.RayTracer;
import codechicken.multipart.api.part.MultiPart;
import codechicken.multipart.block.BlockMultipart;
import codechicken.multipart.block.TileMultipart;
import codechicken.multipart.util.PartRayTraceResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.Nullable;

/**
 * Resolves which CB Multipart part a player is acting on.
 *
 * <p>CB re-traces the player's look ray for every break, pick and use, ignoring the hit the
 * game already resolved. On the server CodeChickenLib traces only {@code BLOCK_REACH}
 * (4.5), without Forge's creative bonus, and a miss made CB drop and remove every part in
 * the block, even in creative.
 */
public final class MultipartTargeting {
    // Forge accepts a break up to getBlockReach() + 1 from the block centre. The trace only
    // tests this block's own shape, so the extra length cannot select another block.
    private static final double REACH_TOLERANCE = 1.0;

    private MultipartTargeting() {}

    @Nullable
    public static PartRayTraceResult retrace(BlockGetter level, BlockPos pos, Player player) {
        TileMultipart tile = BlockMultipart.getTile(level, pos);
        if (tile == null) return null;
        if (FMLEnvironment.dist.isClient() && player.level().isClientSide) {
            PartRayTraceResult current = MultipartClientTargeting.current(tile, pos, player);
            if (current != null) return current;
        }
        PartRayTraceResult traced = trace(level, pos, player, player.getBlockReach() + REACH_TOLERANCE);
        if (traced != null && tile.getPartList().contains(traced.part)) return traced;
        // A one-part block has no other target; keep the action on that part.
        return tile.getPartList().size() == 1 ? onlyPart(tile, pos, player) : null;
    }

    /** Uses an already resolved hit on this block, from the crosshair, Jade or a long-range pick. */
    @Nullable
    public static PartRayTraceResult fromTarget(TileMultipart tile, BlockPos pos, @Nullable HitResult target, Player player) {
        if (!(target instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)) {
            return null;
        }
        if (hit instanceof PartRayTraceResult partHit) {
            return tile.getPartList().contains(partHit.part) ? partHit : null;
        }
        MultiPart part = nearestPart(tile, pos, hit.getLocation());
        return part == null ? null : new PartRayTraceResult(part, hit, RayTracer.getStartVec(player));
    }

    @Nullable
    private static PartRayTraceResult trace(BlockGetter level, BlockPos pos, Player player, double reach) {
        // Same shapes and order as RayTracer.retraceBlock, with Forge's actual block reach.
        Vec3 start = RayTracer.getStartVec(player);
        Vec3 end = start.add(player.getViewVector(1.0F).scale(reach));
        BlockState state = level.getBlockState(pos);
        BlockHitResult hit = state.getShape(level, pos).clip(start, end, pos);
        if (hit == null) return null;
        BlockHitResult visual = state.getVisualShape(level, pos, CollisionContext.of(player)).clip(start, end, pos);
        if (visual != null) hit = visual;
        return hit instanceof PartRayTraceResult partHit ? partHit : null;
    }

    private static PartRayTraceResult onlyPart(TileMultipart tile, BlockPos pos, Player player) {
        MultiPart part = tile.getPartList().get(0);
        VoxelShape shape = part.getShape(CollisionContext.empty());
        Vec3 location = shape.isEmpty() ? Vec3.atCenterOf(pos) : shape.bounds().getCenter().add(pos.getX(), pos.getY(), pos.getZ());
        Vec3 look = player.getViewVector(1.0F);
        Direction face = Direction.getNearest(-look.x, -look.y, -look.z);
        return new PartRayTraceResult(part, new BlockHitResult(location, face, pos, false), RayTracer.getStartVec(player));
    }

    @Nullable
    private static MultiPart nearestPart(TileMultipart tile, BlockPos pos, Vec3 location) {
        double x = location.x - pos.getX();
        double y = location.y - pos.getY();
        double z = location.z - pos.getZ();
        MultiPart nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (MultiPart part : tile.getPartList()) {
            for (AABB box : part.getShape(CollisionContext.empty()).toAabbs()) {
                double dx = Math.max(Math.max(box.minX - x, x - box.maxX), 0.0);
                double dy = Math.max(Math.max(box.minY - y, y - box.maxY), 0.0);
                double dz = Math.max(Math.max(box.minZ - z, z - box.maxZ), 0.0);
                double distance = dx * dx + dy * dy + dz * dz;
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = part;
                }
            }
        }
        return nearest;
    }
}
