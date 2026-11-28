package art.arcane.auram.weather;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

final class WeatherSimulation implements AutoCloseable {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String HUMIDITY = "auram:humidity";
    private static final String PRESSURE = "auram:pressure";
    private static final String WIND_X = "auram:wind_x";
    private static final String WIND_Z = "auram:wind_z";
    private static final String PRECIPITATION = "auram:precipitation";
    private static final String UPDATED = "auram:updated";
    private static final long FLUSH_NANOS = TimeUnit.SECONDS.toNanos(10);
    private static final long IDLE_NANOS = TimeUnit.MILLISECONDS.toNanos(100);
    private static final int MAX_CAPTURES_PER_PASS = 4096;

    record Input(List<WeatherSweep.Center> players, long dayTime, long gameTime,
                 int radius, int intervalMillis, double chase, boolean enabled) {}
    record Cell(WeatherModel.Sample sample, float precipitation, long updated) {}

    record Stats(double passMillis, int intervalMillis, int requested, int eligible, int refreshed, long oldestMillis) {
        String debugLine() {
            return String.format(Locale.ROOT, "Weather %.2f/%d ms | %d/%d updated (%s) | %d/%d climate | oldest %s",
                    passMillis, intervalMillis, refreshed, eligible,
                    eligible == 0 ? "—" : String.format(Locale.ROOT, "%.1f%%", 100.0 * refreshed / eligible),
                    eligible, requested,
                    oldestMillis < 0 ? "—" : String.format(Locale.ROOT, "%.1f s", oldestMillis / 1000.0));
        }
    }

    private final WeatherRegionStore regions;
    private final WeatherModel model;
    private final Thread worker;
    private final ConcurrentHashMap<Long, WeatherClimate> captures = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Cell> visible = new ConcurrentHashMap<>();
    private volatile Input input;
    private volatile Stats stats;
    private volatile boolean stopping;
    private List<WeatherSweep.Center> previousPlayers = List.of();
    private int previousRadius;
    private WeatherSweep.Coverage coverage = WeatherSweep.coverage(List.of(), 0);
    private long nextErrorLog;

    WeatherSimulation(Path directory, long seed) {
        regions = new WeatherRegionStore(directory, 144);
        model = new WeatherModel(seed);
        worker = new Thread(this::run, "Auram Overworld weather");
        worker.start();
    }

    void input(Input frame) {
        Input previous = input;
        input = frame;
        if (previous == null || previous.enabled != frame.enabled || previous.intervalMillis != frame.intervalMillis
                || previous.players.isEmpty() != frame.players.isEmpty()) {
            LockSupport.unpark(worker);
        }
    }

    void capture(int x, int z, WeatherClimate climate) {
        captures.putIfAbsent(WeatherSweep.key(x, z), climate);
    }

    Cell cell(int chunkX, int chunkZ) {
        return visible.get(WeatherSweep.key(chunkX, chunkZ));
    }

    Stats stats() {
        return stats;
    }

    private void run() {
        long nextPass = 0;
        long nextFlush = System.nanoTime() + FLUSH_NANOS;
        try (regions) {
            while (!stopping) {
                Input frame = input;
                long start = System.nanoTime();
                if (frame != null && frame.enabled && !frame.players.isEmpty() && start >= nextPass) {
                    long interval = TimeUnit.MILLISECONDS.toNanos(frame.intervalMillis);
                    pass(frame, start, start + interval);
                    nextPass = start + interval;
                } else if (frame == null || !frame.enabled || frame.players.isEmpty()) {
                    visible.clear();
                    stats = null;
                    nextPass = 0;
                    drainCaptures(System.nanoTime() + IDLE_NANOS);
                }
                if (System.nanoTime() >= nextFlush) {
                    try {
                        regions.flush();
                    } catch (IOException ex) {
                        logIoFailure(ex);
                    }
                    nextFlush = System.nanoTime() + FLUSH_NANOS;
                }
                long untilPass = nextPass == 0 ? IDLE_NANOS : Math.max(1, nextPass - System.nanoTime());
                LockSupport.parkNanos(this, Math.min(untilPass, IDLE_NANOS));
            }
            while (!captures.isEmpty() && drainCaptures(Long.MAX_VALUE) > 0) {
                // Preserve already captured terrain even if shutdown occurs before the next weather pass.
            }
        } catch (IOException ex) {
            LOGGER.error("Could not close Auram weather storage", ex);
        }
    }

    private void pass(Input frame, long started, long deadline) {
        drainCaptures(Math.min(deadline, started + TimeUnit.MILLISECONDS.toNanos(12)));
        if (frame.radius != previousRadius || !frame.players.equals(previousPlayers)) {
            coverage = WeatherSweep.coverage(frame.players, frame.radius);
            visible.keySet().removeIf(key -> !inRange(key, frame.players, frame.radius));
            previousPlayers = frame.players;
            previousRadius = frame.radius;
        }

        float alpha = WeatherModel.alpha(frame.chase, frame.intervalMillis);
        long now = System.currentTimeMillis();
        int refreshed = 0;
        for (var cells = coverage.order().iterator(); cells.hasNext();) {
            long key = cells.nextLong();
            if (stopping || System.nanoTime() >= deadline) {
                break;
            }
            try {
                if (update(key, frame, alpha, now)) {
                    refreshed++;
                }
            } catch (IOException ex) {
                logIoFailure(ex);
            }
        }
        int eligible = 0;
        long oldest = Long.MAX_VALUE;
        for (var entry : coverage.regions().long2ObjectEntrySet()) {
            if (stopping) {
                return;
            }
            try {
                long regionKey = entry.getLongKey();
                var region = regions.region(WeatherSweep.x(regionKey), WeatherSweep.z(regionKey));
                var counts = region.coverage(entry.getValue(), WeatherClimate.FIRST_SAMPLE, UPDATED);
                eligible += counts.eligible();
                oldest = Math.min(oldest, counts.earliestUpdate());
            } catch (IOException ex) {
                logIoFailure(ex);
            }
        }
        double elapsed = (System.nanoTime() - started) / 1_000_000.0;
        stats = new Stats(elapsed, frame.intervalMillis, coverage.order().size(), eligible, refreshed,
                oldest == Long.MAX_VALUE ? -1 : Math.max(0, now - oldest));
    }

    private boolean update(long key, Input frame, float alpha, long now) throws IOException {
        int x = WeatherSweep.x(key);
        int z = WeatherSweep.z(key);
        WeatherRegionStore.Region region = regions.region(x, z);
        int slot = WeatherRegionStore.slot(x, z);
        WeatherClimate climate = WeatherClimate.load(region, slot);
        if (climate == null) {
            return false;
        }

        WeatherModel.Sample target = model.sample(x, z, frame.dayTime, frame.gameTime / 20.0, climate.average());
        long last = region.get(UPDATED, slot, 0);
        WeatherModel.Sample value = last == 0 ? target : new WeatherModel.Sample(
                region.getFloat(HUMIDITY, slot, 0), region.getFloat(PRESSURE, slot, 0.5f),
                region.getFloat(WIND_X, slot, 0), region.getFloat(WIND_Z, slot, 0)).chase(target, alpha);
        float precipitation = value.precipitation();
        region.putFloat(HUMIDITY, slot, value.humidity(), 0);
        region.putFloat(PRESSURE, slot, value.pressure(), 0.5f);
        region.putFloat(WIND_X, slot, value.windX(), 0);
        region.putFloat(WIND_Z, slot, value.windZ(), 0);
        region.putFloat(PRECIPITATION, slot, precipitation, 0);
        region.put(UPDATED, slot, now, 0);
        visible.put(key, new Cell(value, precipitation, now));
        return true;
    }

    private int drainCaptures(long deadline) {
        int count = 0;
        var pending = captures.entrySet().iterator();
        while (count < MAX_CAPTURES_PER_PASS && pending.hasNext() && System.nanoTime() < deadline) {
            var entry = pending.next();
            int x = WeatherSweep.x(entry.getKey());
            int z = WeatherSweep.z(entry.getKey());
            try {
                var region = regions.region(x, z);
                int slot = WeatherRegionStore.slot(x, z);
                if (WeatherClimate.load(region, slot) == null) {
                    entry.getValue().save(region, slot);
                }
                captures.remove(entry.getKey(), entry.getValue());
                count++;
            } catch (IOException ex) {
                logIoFailure(ex);
            }
        }
        return count;
    }

    private static boolean inRange(long key, List<WeatherSweep.Center> players, int radius) {
        int x = WeatherSweep.x(key);
        int z = WeatherSweep.z(key);
        for (WeatherSweep.Center center : players) {
            if (Math.abs(center.x() - x) <= radius && Math.abs(center.z() - z) <= radius) {
                return true;
            }
        }
        return false;
    }

    private void logIoFailure(IOException ex) {
        long now = System.nanoTime();
        if (now >= nextErrorLog) {
            LOGGER.warn("Auram weather region I/O failed", ex);
            nextErrorLog = now + FLUSH_NANOS;
        }
    }

    @Override
    public void close() {
        stopping = true;
        LockSupport.unpark(worker);
        try {
            worker.join();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
