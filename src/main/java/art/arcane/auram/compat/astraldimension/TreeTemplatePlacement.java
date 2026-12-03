package art.arcane.auram.compat.astraldimension;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Set;
import java.util.function.Predicate;

public final class TreeTemplatePlacement {
    private static final Set<String> UPRIGHT_TREES = Set.of(
            "short_luminous_tree", "luminous_tree", "tall_luminous_tree",
            "fiery_birch_tree", "huge_fiery_birch_tree", "large_electric_tree",
            "short_soul_tree", "tall_soul_tree", "tormented_tree",
            "wisteria_tree", "tall_wisteria_tree", "dead_wisteria",
            "soggy_tree", "scattered_soggy_tree",
            "short_sick_tree_1", "short_sick_tree_2", "short_sick_tree_3", "short_sick_tree_4",
            "tall_sick_tree_1", "tall_sick_tree_2", "tall_sick_tree_3", "tall_sick_tree_4",
            "petrified_tree_1", "petrified_tree_2", "petrified_tree_3");

    private TreeTemplatePlacement() {}

    public static boolean isUprightTree(ResourceLocation template) {
        return "astral_dimension".equals(template.getNamespace()) && UPRIGHT_TREES.contains(template.getPath());
    }

    public static BlockPos centerOnAnchor(BlockPos anchor, BoundingBox transformedBounds) {
        return new BlockPos(anchor.getX() - Math.floorDiv(transformedBounds.minX() + transformedBounds.maxX(), 2),
                anchor.getY(), anchor.getZ() - Math.floorDiv(transformedBounds.minZ() + transformedBounds.maxZ(), 2));
    }

    public static boolean fits(BoundingBox bounds, int minBuildHeight, int maxBuildHeight,
                               Predicate<BlockPos> canWrite) {
        return bounds.minY() >= minBuildHeight && bounds.maxY() < maxBuildHeight
                && canWrite.test(new BlockPos(bounds.minX() - 1, bounds.minY(), bounds.minZ() - 1))
                && canWrite.test(new BlockPos(bounds.maxX() + 1, bounds.maxY(), bounds.maxZ() + 1));
    }
}
