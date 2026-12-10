package art.arcane.auram.weather.client;

import art.arcane.auram.client.performance.ClientTickBudget;
import art.arcane.auram.client.performance.VisualWorkers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.Heightmap;
import org.apache.commons.lang3.tuple.Pair;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Iterator;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

/** Only copied section palettes cross threads. Weather, edits, and particles use the live level. */
public final class CloudRainSearch {
    public interface Cloud {
        Pair<Biome.Precipitation, Float> getCurrentPrecipitation(BlockPos pos, Level level, float rain);
    }
    public interface HelperFactory {
        Object create(BlockPos pos, Biome.Precipitation type, float strength, int bottom);
    }
    private record Section(SectionPos pos, PalettedContainer<BlockState> states) {}

    private final ClientLevel level;
    private final List<Object> published;
    private final HelperFactory factory;
    private Iterator<BlockPos> pendingSections;
    private ArrayList<Section> captured;
    private CompletableFuture<List<BlockPos>> job;
    private List<BlockPos> candidates;
    private final ArrayList<Object> building = new ArrayList<>();
    private int cursor;
    private long nextStart;
    private BlockPos center;
    private int radius, distance;

    public CloudRainSearch(ClientLevel level, List<Object> published, HelperFactory factory) {
        this.level = level;
        this.published = published;
        this.factory = factory;
        published.clear();
    }

    public boolean matches(ClientLevel current) { return level == current; }

    public void tick(BlockPos camera, int range, int depth) {
        long now = System.nanoTime();
        if (center != null && (Math.abs(camera.getX()-center.getX()) > 2*radius
                || Math.abs(camera.getZ()-center.getZ()) > 2*radius
                || Math.abs(camera.getY()-center.getY()) > depth + 2*radius || depth != distance || range != radius)) {
            // Obsolete work can finish independently. It owns no client objects.
            pendingSections = null;
            captured = null;
            job = null;
            candidates = null;
            published.clear();
            building.clear();
            nextStart = 0;
            center = null;
        }
        if (!ClientTickBudget.INSTANCE.timeLeft()) return;
        long cutoff = ClientTickBudget.INSTANCE.sliceDeadline();
        if (pendingSections == null && job == null && candidates == null && now - nextStart >= 0) {
            center = camera;
            radius = range;
            distance = depth;
            nextStart = now + 1_000_000_000L;
            captured = new ArrayList<>();
            int low = Math.max(level.getMinBuildHeight(), camera.getY() - range);
            int high = Math.min(level.getMaxBuildHeight() - 1, camera.getY() + depth + range - 1);
            pendingSections = low > high ? Collections.emptyIterator() : BlockPos.betweenClosed(
                    (camera.getX() - range) >> 4, low >> 4, (camera.getZ() - range) >> 4,
                    (camera.getX() + range) >> 4, high >> 4, (camera.getZ() + range) >> 4).iterator();
        }
        if (pendingSections != null) {
            while (pendingSections.hasNext() && System.nanoTime() - cutoff < 0) {
                BlockPos p = pendingSections.next();
                var chunk = level.getChunkSource().getChunkNow(p.getX(), p.getZ());
                if (chunk == null) continue;
                var section = chunk.getSection(level.getSectionIndexFromSectionY(p.getY()));
                if (section.maybeHas(state -> state.getBlock() instanceof Cloud)) {
                    captured.add(new Section(SectionPos.of(p.getX(), p.getY(), p.getZ()), section.getStates().copy()));
                }
            }
            if (pendingSections.hasNext()) return;
            if (captured.isEmpty()) {
                published.clear();
            } else {
                var sections = captured;
                var origin = center;
                int r = radius, d = distance;
                job = VisualWorkers.CLOUDS.trySubmit(() -> find(sections, origin, r, d));
                if (job == null) return;
            }
            pendingSections = null;
            captured = null;
        }
        if (job != null && job.isDone()) {
            candidates = job.join();
            job = null;
            cursor = 0;
            building.clear();
        }
        if (candidates == null) return;
        while (cursor < candidates.size() && System.nanoTime() - cutoff < 0) {
            append(candidates.get(cursor++));
        }
        if (cursor == candidates.size()) {
            published.clear();
            published.addAll(building);
            building.clear();
            candidates = null;
        }
    }

    private static List<BlockPos> find(List<Section> sections, BlockPos center, int radius, int distance) {
        var result = new ArrayList<BlockPos>();
        for (Section section : sections) {
            var p = section.pos;
            int minX = Math.max(p.minBlockX(), center.getX() - radius), maxX = Math.min(p.maxBlockX(), center.getX() + radius);
            int minY = Math.max(p.minBlockY(), center.getY() - radius), maxY = Math.min(p.maxBlockY(), center.getY() + radius + distance - 1);
            int minZ = Math.max(p.minBlockZ(), center.getZ() - radius), maxZ = Math.min(p.maxBlockZ(), center.getZ() + radius);
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX; x <= maxX; x++) {
                    for (int y = minY; y <= maxY; y++) {
                        if (section.states.get(x & 15, y & 15, z & 15).getBlock() instanceof Cloud)
                            result.add(new BlockPos(x,y,z));
                    }
                }
            }
        }
        result.sort(Comparator.<BlockPos>comparingInt(BlockPos::getZ).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getY));
        return result;
    }

    private void append(BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof Cloud cloud)) return;
        var blocksRain = Heightmap.Types.MOTION_BLOCKING.isOpaque();
        if (pos.getY() > center.getY()-radius && blocksRain.test(level.getBlockState(pos.below()))) return;
        var weather = cloud.getCurrentPrecipitation(pos, level, level.getRainLevel(1));
        if (weather.getLeft() == Biome.Precipitation.NONE) return;
        int bottom = pos.getY();
        for (int y=bottom-1; y>pos.getY()-distance; y--) {
            if (blocksRain.test(level.getBlockState(pos.atY(y)))) break;
            bottom = y;
        }
        if (bottom != pos.getY()) building.add(factory.create(pos, weather.getLeft(), weather.getRight(), bottom));
    }
}
