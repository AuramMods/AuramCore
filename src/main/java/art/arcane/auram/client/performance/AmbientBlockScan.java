package art.arcane.auram.client.performance;

import net.minecraft.core.BlockPos;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Plans the difference between the last applied and newest requested effect volumes. */
public final class AmbientBlockScan {
    public record Bounds(BlockPos low, BlockPos high) {}
    public interface BoundsView {
        BlockPos minimum();
        BlockPos maximum();
        default Bounds auram$bounds() { return new Bounds(minimum().immutable(), maximum().immutable()); }
    }
    public interface Owner { void auram$move(Bounds from, Bounds to); }
    public interface Apply { void apply(BlockPos pos, boolean entering); }
    record Column(int x, int z, int low, int high, boolean entering) {}

    private Bounds applied, desired, target;
    private CompletableFuture<List<Column>> job;
    private List<Column> columns;
    private int index, y;
    private long nextStart;

    public void move(Bounds from, Bounds to) {
        if (applied == null) applied = from;
        desired = to;
    }

    public void pump(Apply apply) {
        if (desired == null) return;
        long now = System.nanoTime();
        if (job == null && columns == null && now - nextStart >= 0 && !desired.equals(applied)) {
            Bounds from = applied, to = desired;
            target = to;
            job = VisualWorkers.AMBIENCE.trySubmit(() -> plan(from, to));
            if (job != null) nextStart = now + 1_000_000_000L;
        }
        if (job != null && job.isDone()) {
            columns = job.join();
            job = null;
            index = 0;
            if (!columns.isEmpty()) y = columns.get(0).low;
        }
        if (columns == null) return;
        long deadline = ClientTickBudget.INSTANCE.sliceDeadline();
        while (index < columns.size() && System.nanoTime() - deadline < 0) {
            Column c = columns.get(index);
            apply.apply(new BlockPos(c.x, y, c.z), c.entering);
            if (++y > c.high && ++index < columns.size()) y = columns.get(index).low;
        }
        if (index == columns.size()) {
            applied = target;
            columns = null;
        }
    }

    static List<Column> plan(Bounds from, Bounds to) {
        List<Column> result = new ArrayList<>();
        difference(from, to, false, result);
        int additions = result.size();
        difference(to, from, true, result);
        int x = (to.low.getX() + to.high.getX()) >> 1, z = (to.low.getZ() + to.high.getZ()) >> 1;
        result.subList(additions, result.size()).sort(Comparator.comparingInt(c -> Math.abs(c.x-x) + Math.abs(c.z-z)));
        return result;
    }

    private static void difference(Bounds a, Bounds b, boolean entering, List<Column> result) {
        for (int z = a.low.getZ(); z <= a.high.getZ(); z++) {
            for (int x = a.low.getX(); x <= a.high.getX(); x++) {
                int low = a.low.getY(), high = a.high.getY();
                if (x < b.low.getX() || x > b.high.getX() || z < b.low.getZ() || z > b.high.getZ()
                        || high < b.low.getY() || low > b.high.getY()) {
                    result.add(new Column(x, z, low, high, entering));
                } else {
                    if (low < b.low.getY()) result.add(new Column(x, z, low, b.low.getY()-1, entering));
                    if (high > b.high.getY()) result.add(new Column(x, z, b.high.getY()+1, high, entering));
                }
            }
        }
    }
}
