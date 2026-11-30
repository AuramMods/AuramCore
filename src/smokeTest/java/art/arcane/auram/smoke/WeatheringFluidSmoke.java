package art.arcane.auram.smoke;

import com.google.common.collect.ImmutableList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.List;
import java.util.Optional;

final class WeatheringFluidSmoke {
    private WeatheringFluidSmoke() {}

    static void run(ServerLevel level, boolean reference) throws Exception {
        String pkg = "com.ordana.immersive_weathering.data.fluid_generators.";
        var self = Class.forName(pkg + "SelfFluidGenerator");
        var type = Class.forName(pkg + "IFluidGenerator$FluidType");
        var adjacent = Class.forName(pkg + "SelfFluidGenerator$AdjacentBlocks");
        Object coalOnSide = adjacent.getConstructor(List.class, List.class, Optional.class, Optional.class)
                .newInstance(List.of(), List.of(new BlockMatchTest(Blocks.COAL_BLOCK)), Optional.empty(), Optional.empty());
        Object generator = self.getConstructor(Fluid.class, type, BlockState.class, adjacent, Optional.class, int.class)
                .newInstance(Fluids.WATER, type.getField("BOTH").get(null),
                        Blocks.GOLD_BLOCK.defaultBlockState(), coalOnSide, Optional.empty(), 0);
        var rules = ImmutableList.of(generator);
        var sides = List.of(Direction.EAST);
        var handler = Class.forName(pkg + "FluidGeneratorsHandler");
        var generate = handler.getDeclaredMethod("generate", List.class, BlockPos.class, Level.class, ImmutableList.class);
        generate.setAccessible(true);

        ChunkPos column = new ChunkPos(-1000, 1000);
        BlockPos center = new BlockPos(column.getMinBlockX() - 1, 80, column.getMiddleBlockZ());
        if (!reference) {
            level.getChunk(center.getX() >> 4, center.getZ() >> 4);
            level.getChunkSource().addRegionTicket(TicketType.FORCED, column, 2, column);
            ((ChunkCacheProbe) level.getChunkSource()).auramSmoke$runDistanceManagerUpdates();
            check(level.isAreaLoaded(center, 3), "the original area guard passes");
            check(level.getChunkSource().getChunkNow(column.x, column.z) == null, "the FULL future is pending");
            PatchSmokeMod.forbiddenChunkLookups.add(column.toLong());
            try {
                check(((Optional<?>) generate.invoke(null, sides, center, level, rules)).isEmpty(),
                        "pending FULL skips the fluid attempt");
                check(level.getChunkSource().getChunkNow(column.x, column.z) == null, "the future is still pending");
            } finally {
                PatchSmokeMod.forbiddenChunkLookups.clear();
            }
        }

        level.getChunk(center.getX() >> 4, center.getZ() >> 4);
        level.getChunk(column.x, column.z);
        level.setBlock(center.east(), Blocks.COAL_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        check(((Optional<?>) generate.invoke(null, sides, center, level, rules)).isPresent(), "ready cross-border rule succeeds");
        check(level.getBlockState(center).is(Blocks.GOLD_BLOCK), "the fluid rule placed its output");
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
