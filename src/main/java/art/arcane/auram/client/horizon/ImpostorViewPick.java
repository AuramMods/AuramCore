package art.arcane.auram.client.horizon;

import fr.clixmods.livinghorizon.render.impostor.ImpostorViews;
import net.minecraft.util.Mth;

/** Indices and blend weights live until the page's geometry callback returns. */
public final class ImpostorViewPick implements AutoCloseable {
    private static final ThreadLocal<ImpostorViewPick> CURRENT =
            ThreadLocal.withInitial(() -> new ImpostorViewPick(null));
    private final int[] indices = new int[4];
    private final double[] weights = new double[3];
    private final ImpostorViewPick parent;
    private boolean drawing;

    private ImpostorViewPick(ImpostorViewPick parent) {
        this.parent = parent;
    }

    public static ImpostorViewPick beginDraw() {
        ImpostorViewPick pick = CURRENT.get();
        if (pick.drawing) {
            pick = new ImpostorViewPick(pick);
            CURRENT.set(pick);
        }
        pick.drawing = true;
        return pick;
    }

    @Override
    public void close() {
        drawing = false;
        if (parent != null) CURRENT.set(parent);
    }

    public static ImpostorViewPick current() {
        return CURRENT.get();
    }

    /** Living Horizon 0.20.0's pick, with the result written into this draw's storage. */
    public int[] pick(int grid, double figureYaw, double dx, double dy, double dz) {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0E-9) length = 1.0;
        double tx = dx / length;
        double ty = dy / length;
        double tz = dz / length;
        double across = Math.sqrt(tx * tx + tz * tz);
        double around = Math.atan2(-tx, tz) - Math.toRadians(figureYaw);
        double lx = -Math.sin(around) * across;
        double ly = Math.max(ty, 0.0);
        double lz = Math.cos(around) * across;
        double l1 = Math.abs(lx) + Math.abs(ly) + Math.abs(lz);
        double gx = (lx + lz) / l1;
        double gy = (lx - lz) / l1;
        double px = (gx * 0.5 + 0.5) * (grid - 1);
        double py = (gy * 0.5 + 0.5) * (grid - 1);
        int cx = Mth.clamp((int) Math.floor(px), 0, grid - 2);
        int cy = Mth.clamp((int) Math.floor(py), 0, grid - 2);
        double fx = Mth.clamp(px - cx, 0.0, 1.0);
        double fy = Mth.clamp(py - cy, 0.0, 1.0);
        if (fx + fy <= 1.0) {
            indices[1] = cx + grid * cy;
            weights[0] = 1.0 - fx - fy;
            weights[1] = fx;
            weights[2] = fy;
        } else {
            indices[1] = cx + 1 + grid * (cy + 1);
            weights[0] = fx + fy - 1.0;
            weights[1] = 1.0 - fy;
            weights[2] = 1.0 - fx;
        }
        indices[2] = cx + 1 + grid * cy;
        indices[3] = cx + grid * (cy + 1);
        int nearest = cx + grid * cy;
        double best = -2.0;
        for (int corner = 0; corner < 4; ++corner) {
            int frame = cx + corner % 2 + grid * (cy + corner / 2);
            double[] direction = ImpostorViews.frameDirection(frame, grid);
            double dot = direction[0] * lx + direction[1] * ly + direction[2] * lz;
            if (dot > best) {
                best = dot;
                nearest = frame;
            }
        }
        indices[0] = nearest;
        return indices;
    }
}
