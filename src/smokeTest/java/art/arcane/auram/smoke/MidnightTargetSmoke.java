package art.arcane.auram.smoke;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;

final class MidnightTargetSmoke {
    private MidnightTargetSmoke() {}

    static void run(ServerLevel level, boolean reference) throws Exception {
        Class<?> midnight = Class.forName("com.crypticmushroom.minecraft.midnight.Midnight");
        Object instance = midnight.getMethod("get").invoke(null);
        var findTarget = midnight.getDeclaredMethod("findLightningTargetAround", ServerLevel.class, BlockPos.class);
        findTarget.setAccessible(true);

        for (int x : new int[]{-17, -1, 0, 15, 16}) {
            BlockPos ground = new BlockPos(x, 79, 8);
            level.getChunk(x >> 4, 0);
            level.setBlock(ground, Blocks.STONE.defaultBlockState(), 16);
            var target = (BlockPos) findTarget.invoke(instance, level, ground.below());
            check(target.equals(ground.above()), "loaded terrain height at " + ground);
        }

        BlockPos exposed = new BlockPos(8, 85, 8);
        var stand = new ArmorStand(level, 8.5, 85.0, 8.5);
        check(level.addFreshEntity(stand), "loaded entity fixture");
        try {
            check(exposed.equals(findTarget.invoke(instance, level, exposed.below())), "sky-exposed entity attracts the strike");
        } finally {
            stand.discard();
        }

        if (reference) return;

        ChunkPos column = new ChunkPos(-1000, 1000);
        BlockPos sample = column.getMiddleBlockPosition(0);
        BlockPos missingHeight = sample.atY(level.getMinBuildHeight());
        check(missingHeight.equals(findTarget.invoke(instance, level, sample)), "unloaded column uses the vanilla missing height");
        level.getChunkSource().addRegionTicket(TicketType.FORCED, column, 2, column);
        ((ChunkCacheProbe) level.getChunkSource()).auramSmoke$runDistanceManagerUpdates();
        check(level.getChunkSource().hasChunk(column.x, column.z), "the FULL ticket is visible");
        check(level.getChunkSource().getChunkNow(column.x, column.z) == null, "the FULL future is pending");
        PatchSmokeMod.forbiddenChunkLookups.add(column.toLong());
        try {
            check(missingHeight.equals(findTarget.invoke(instance, level, sample)), "pending FULL never triggers a blocking lookup");
            check(level.getChunkSource().getChunkNow(column.x, column.z) == null, "the lookup left the future pending");
        } finally {
            PatchSmokeMod.forbiddenChunkLookups.clear();
        }
        level.getChunk(column.x, column.z);
        level.setBlock(sample.atY(79), Blocks.STONE.defaultBlockState(), 16);
        check(sample.atY(80).equals(findTarget.invoke(instance, level, sample)), "completed FULL resumes normal target selection");
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
