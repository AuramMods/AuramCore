package art.arcane.auram.compat.fallingtrees;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

public final class MushroomCanopy {
    private record Step(BlockPos pos, Block firstCap, int distance) {}

    private MushroomCanopy() {}

    public static void addTo(Set<BlockPos> stems, LevelAccessor level, Block stem, int maxDistance) {
        var queue = new ArrayDeque<Step>();
        var seen = new HashSet<>(stems);
        for (BlockPos pos : stems) queue.add(new Step(pos, null, 0));
        while (!queue.isEmpty()) {
            Step step = queue.remove();
            if (step.distance >= maxDistance) continue;
            // Domed mushroom caps can join at edges and corners between layers.
            for (BlockPos cursor : BlockPos.betweenClosed(step.pos.offset(-1, -1, -1), step.pos.offset(1, 1, 1))) {
                if (seen.contains(cursor) || !level.hasChunkAt(cursor)) continue;
                Block cap = level.getBlockState(cursor).getBlock();
                if (!MushroomFamilies.acceptsCanopy(stem, cap)) {
                    seen.add(cursor.immutable());
                    continue;
                }
                if (step.firstCap != null && !MushroomFamilies.sameCap(step.firstCap, cap)) continue;
                BlockPos pos = cursor.immutable();
                seen.add(pos);
                stems.add(pos);
                queue.add(new Step(pos, step.firstCap == null ? cap : step.firstCap, step.distance + 1));
            }
        }
    }
}
