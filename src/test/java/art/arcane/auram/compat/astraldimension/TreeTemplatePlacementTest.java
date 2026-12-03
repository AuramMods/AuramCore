package art.arcane.auram.compat.astraldimension;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TreeTemplatePlacementTest {
    @Test
    public void checkedGroundStaysAtTreeCenterAndEveryChunkEdgeFits() {
        var center = new ChunkPos(-36, 34);
        for (var size : List.of(new Vec3i(19, 41, 19), new Vec3i(16, 31, 16), new Vec3i(12, 14, 13))) {
            for (var rotation : Rotation.values()) {
                for (var mirror : Mirror.values()) {
                    var relative = Bounds.of(BlockPos.ZERO, rotation, mirror, size);
                    for (int dx = 0; dx < 16; dx++) {
                        for (int dz = 0; dz < 16; dz++) {
                            var anchor = new BlockPos(center.getMinBlockX() + dx, 128, center.getMinBlockZ() + dz);
                            var origin = TreeTemplatePlacement.centerOnAnchor(anchor, relative);
                            var bounds = Bounds.of(origin, rotation, mirror, size);
                            assertEquals(anchor.getX(), Math.floorDiv(bounds.minX() + bounds.maxX(), 2));
                            assertEquals(anchor.getY(), bounds.minY());
                            assertEquals(anchor.getZ(), Math.floorDiv(bounds.minZ() + bounds.maxZ(), 2));
                            assertTrue(TreeTemplatePlacement.fits(bounds, 0, 256,
                                    pos -> center.getChessboardDistance(new ChunkPos(pos)) <= 1));
                        }
                    }
                }
            }
        }
        var edge = new BlockPos(center.getMaxBlockX(), 128, center.getMaxBlockZ());
        var tall = new Vec3i(19, 41, 19);
        assertFalse(TreeTemplatePlacement.fits(Bounds.of(edge, Rotation.NONE, Mirror.NONE, tall), 0, 256,
                pos -> center.getChessboardDistance(new ChunkPos(pos)) <= 1));
        var origin = TreeTemplatePlacement.centerOnAnchor(edge, Bounds.of(BlockPos.ZERO, Rotation.NONE, Mirror.NONE, tall));
        var bounds = Bounds.of(origin, Rotation.NONE, Mirror.NONE, tall);
        assertFalse(TreeTemplatePlacement.fits(bounds, 0, 256, pos -> new ChunkPos(pos).equals(center)));
        assertFalse(TreeTemplatePlacement.fits(bounds, 0, bounds.maxY(), pos -> true));
    }

    @Test
    public void onlyTargetsAstralDimensionsUprightTreeTemplates() {
        assertTrue(TreeTemplatePlacement.isUprightTree(new ResourceLocation("astral_dimension", "tall_luminous_tree")));
        assertFalse(TreeTemplatePlacement.isUprightTree(new ResourceLocation("astral_dimension", "fallen_luminous_tree")));
        assertFalse(TreeTemplatePlacement.isUprightTree(new ResourceLocation("astral_dimension", "birch_lava_well")));
        assertFalse(TreeTemplatePlacement.isUprightTree(new ResourceLocation("another_mod", "tall_luminous_tree")));
    }

    private static class Bounds extends StructureTemplate {
        static BoundingBox of(BlockPos origin, Rotation rotation, Mirror mirror, Vec3i size) {
            return getBoundingBox(origin, rotation, BlockPos.ZERO, mirror, size);
        }
    }
}
