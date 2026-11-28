package art.arcane.auram.util;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.apache.commons.lang3.mutable.MutableObject;

import java.util.ArrayList;

/** Lithostitched free space with integer boxes subtracted after each accepted piece. */
public final class JigsawFreeSpace extends MutableObject<VoxelShape> {
    private final ArrayList<AABB> reserved = new ArrayList<>();

    public JigsawFreeSpace(VoxelShape initial) {
        super(initial);
    }

    public VoxelShape base() {
        return super.getValue();
    }

    public boolean reserve(VoxelShape shape) {
        if (shape.isEmpty()) return false;
        AABB box = shape.bounds();
        if (!integral(box.minX) || !integral(box.minY) || !integral(box.minZ)
                || !integral(box.maxX) || !integral(box.maxY) || !integral(box.maxZ)) return false;
        reserved.add(box);
        return true;
    }

    public boolean intersectsReserved(AABB candidate) {
        for (int i = 0; i < reserved.size(); i++) {
            if (reserved.get(i).intersects(candidate)) return true;
        }
        return false;
    }

    public static AABB insetBounds(VoxelShape shape) {
        if (shape.isEmpty()) return null;
        AABB box = shape.bounds();
        return fraction(box.minX) == 0.25 && fraction(box.minY) == 0.25 && fraction(box.minZ) == 0.25
                && fraction(box.maxX) == 0.75 && fraction(box.maxY) == 0.75 && fraction(box.maxZ) == 0.75 ? box : null;
    }

    @Override
    public VoxelShape getValue() {
        // Any caller that needs the actual shape gets the original voxel operation in order.
        VoxelShape free = base();
        for (AABB box : reserved) free = Shapes.joinUnoptimized(free, Shapes.create(box), BooleanOp.ONLY_FIRST);
        if (!reserved.isEmpty()) setValue(free);
        return free;
    }

    @Override
    public void setValue(VoxelShape value) {
        super.setValue(value);
        reserved.clear();
    }

    private static boolean integral(double value) {
        return Double.isFinite(value) && value == Math.rint(value);
    }

    private static double fraction(double value) {
        return value - Math.floor(value);
    }
}
