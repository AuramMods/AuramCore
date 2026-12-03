package art.arcane.auram.util;

import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.jetbrains.annotations.Nullable;

/** Vanilla only reported status changes from the worldgen queue. Parallel steps report concurrently. */
public final class SynchronizedProgressListener implements ChunkProgressListener {
    private final ChunkProgressListener delegate;

    public SynchronizedProgressListener(ChunkProgressListener delegate) {
        this.delegate = delegate;
    }

    @Override public synchronized void updateSpawnPos(ChunkPos pos) { delegate.updateSpawnPos(pos); }
    @Override public synchronized void onStatusChange(ChunkPos pos, @Nullable ChunkStatus status) { delegate.onStatusChange(pos, status); }
    @Override public synchronized void start() { delegate.start(); }
    @Override public synchronized void stop() { delegate.stop(); }
}
