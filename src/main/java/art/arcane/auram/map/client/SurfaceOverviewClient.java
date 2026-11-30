package art.arcane.auram.map.client;

import art.arcane.auram.map.SurfaceMapNetwork;
import art.arcane.auram.map.SurfaceMapView;
import art.arcane.auram.map.SurfaceOverview;
import art.arcane.auram.map.SurfaceOverviewCache;
import art.arcane.auram.map.SurfaceTile;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.ui.GuiHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** CPU and texture cache for the fullscreen map, independent of FTB Chunks' region images. */
final class SurfaceOverviewClient implements AutoCloseable {
    private static final int MAX_RESIDENT = 256;
    private static final int MAX_LOCAL_READS = 8;
    private static final int UPLOADS_PER_FRAME = 4;
    private static final long RETRY = TimeUnit.SECONDS.toNanos(5);
    private static final long REFRESH = TimeUnit.SECONDS.toNanos(15);
    private static final ThreadPoolExecutor IO = new ThreadPoolExecutor(2, 2, 0L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(32), work -> {
                Thread thread = new Thread(work, "Auram overview cache");
                thread.setDaemon(true);
                return thread;
            });
    private final SurfaceOverviewCache cache;
    private final LinkedHashMap<SurfaceOverview.Key, Entry> entries = new LinkedHashMap<>(32, 0.75f, true);
    private final AtomicInteger localReads = new AtomicInteger();
    private SurfaceMapView view;
    private int level;
    private List<SurfaceOverview.Key> visible = List.of();
    private boolean closed;

    SurfaceOverviewClient(Path root) {
        cache = new SurfaceOverviewCache(root);
    }

    void draw(GuiGraphics graphics, SurfaceMapView bounds, int detail, double pixelsPerBlock,
              double originX, double originZ, int shade) {
        var minecraft = Minecraft.getInstance();
        var connection = minecraft.getConnection();
        boolean remote = connection != null && SurfaceMapNetwork.supportsOverview(connection.getConnection());
        boolean newView = !bounds.equals(view) || level != detail;
        if (newView) {
            view = bounds;
            level = detail;
            visible = SurfaceOverview.keys(view, detail).stream().filter(SurfaceOverview.Key::valid).limit(MAX_RESIDENT).toList();
        }

        long now = System.nanoTime();
        var requests = new ArrayList<SurfaceMapNetwork.OverviewStamp>();
        int awaiting = 0;
        if (remote) {
            for (var key : visible) {
                var entry = entries.get(key);
                if (entry != null && entry.requested && now - entry.requestDue < 0) awaiting++;
            }
        }
        int uploads = 0;
        var tint = Color4I.rgba(shade, shade, shade, 255);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        // The fullscreen region textures and icons draw over this overview.
        for (var key : visible) {
            var entry = entries.computeIfAbsent(key, ignored -> new Entry());
            if (!entry.inspected && !entry.localPending && localReads.get() < MAX_LOCAL_READS) {
                queueLocal(minecraft, key, entry, !remote || entry.rebuild);
            }
            if (remote && entry.inspected && !entry.incoming && awaiting < SurfaceMapNetwork.MAX_OVERVIEW_REQUESTS
                    && now - entry.requestDue >= 0) {
                long revision = entry.revision;
                requests.add(new SurfaceMapNetwork.OverviewStamp(key, revision));
                entry.requested = true;
                entry.requestDue = now + RETRY;
                awaiting++;
            }
            if (entry.pendingPixels != null && !entry.transition.active(now) && uploads < UPLOADS_PER_FRAME) {
                entry.transition.begin(entry.texture, now);
                entry.texture = texture(entry.pendingPixels);
                entry.pendingPixels = null;
                uploads++;
            }
            if (entry.texture != -1) {
                double unit = SurfaceOverview.SIZE * pixelsPerBlock;
                int x = (int) Math.round(originX + key.minX() * unit);
                int y = (int) Math.round(originZ + key.minZ() * unit);
                int w = (int) Math.round(originX + (key.minX() + key.span()) * unit) - x;
                int h = (int) Math.round(originZ + (key.minZ() + key.span()) * unit) - y;
                RenderSystem.setShaderTexture(0, entry.texture);
                if (!MapTileFadeRenderer.draw(entry.transition, graphics, x, y, w, h, shade)) {
                    GuiHelper.drawTexturedRect(graphics, x, y, w, h, tint, 0F, 0F, 1F, 1F);
                }
            }
        }
        if (!requests.isEmpty()) SurfaceMapNetwork.fetchOverview(new SurfaceMapNetwork.OverviewFetch(bounds, requests));
        while (entries.size() > MAX_RESIDENT) {
            var oldest = entries.entrySet().iterator();
            oldest.next().getValue().release();
            oldest.remove();
        }
    }

    private void queueLocal(Minecraft minecraft, SurfaceOverview.Key key, Entry entry, boolean rebuild) {
        entry.localPending = true;
        entry.rebuild = false;
        localReads.incrementAndGet();
        try {
            IO.execute(() -> {
                SurfaceOverview loaded = null;
                try {
                    loaded = cache.local(key, rebuild);
                } catch (IOException ignored) {
                    // Request a fresh copy from the server if the disk cache cannot be used.
                } finally {
                    localReads.decrementAndGet();
                }
                var result = loaded;
                minecraft.execute(() -> {
                    if (!closed && entries.get(key) == entry) {
                        entry.localPending = false;
                        entry.inspected = !entry.rebuild;
                        if (!entry.incoming && result != null) render(key, entry, result);
                    }
                });
            });
        } catch (RejectedExecutionException busy) {
            localReads.decrementAndGet();
            entry.localPending = false;
        }
    }

    void received(SurfaceMapNetwork.OverviewTile message) {
        var key = message.key();
        var entry = entries.get(key);
        if (entry == null) return;
        entry.requested = false;
        entry.requestDue = System.nanoTime() + REFRESH;
        if (message.encoded().length == 0) return;
        entry.incoming = true;
        try {
            IO.execute(() -> {
                SurfaceOverview loaded = null;
                try {
                    loaded = SurfaceOverviewCache.decode(message.encoded());
                    cache.save(key, message.encoded());
                } catch (IOException ignored) {
                    // A valid raster is still usable in memory when the directory is unwritable.
                }
                var result = loaded;
                Minecraft.getInstance().execute(() -> {
                    if (!closed && entries.get(key) == entry) {
                        entry.incoming = false;
                        if (result != null) render(key, entry, result);
                    }
                });
            });
        } catch (RejectedExecutionException busy) {
            entry.incoming = false;
            entry.requestDue = System.nanoTime() + RETRY;
        }
    }

    void detailedTileChanged(SurfaceTile.Key source) {
        var minecraft = Minecraft.getInstance();
        var connection = minecraft.getConnection();
        if (connection != null && SurfaceMapNetwork.supportsOverview(connection.getConnection())) return;
        for (int detail = 1; detail <= SurfaceOverview.MAX_LEVEL; detail++) {
            int span = 1 << detail;
            var key = new SurfaceOverview.Key(source.dimension(), detail, Math.floorDiv(source.x(), span),
                    Math.floorDiv(source.z(), span));
            var entry = entries.get(key);
            if (entry != null) {
                entry.inspected = false;
                entry.rebuild = true;
            }
        }
    }

    private void render(SurfaceOverview.Key key, Entry entry, SurfaceOverview result) {
        if (entry.revision == result.revision()) return;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var manager = MapManager.getInstance().orElse(null);
        if (level == null || manager == null) {
            entry.inspected = false;
            return;
        }
        entry.revision = result.revision();
        // Use FTB's map worker so block color resolution doesn't contend with other map paints.
        FTBChunksClient.MAP_EXECUTOR.execute(() -> {
            if (manager.isInvalid()) return;
            int[] pixels = FtbOverviewRaster.render(level, manager, key, result);
            minecraft.execute(() -> {
                if (closed || entries.get(key) != entry || entry.revision != result.revision()) return;
                entry.pendingPixels = pixels;
                FtbChunksSurface.announceOverview(key, result);
            });
        });
    }

    private static int texture(int[] pixels) {
        int size = SurfaceOverview.SIZE;
        int texture = FTBChunksClient.INSTANCE.generateTextureId(size, size);
        try (var image = new NativeImage(NativeImage.Format.RGBA, size, size, false)) {
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) image.setPixelRGBA(x, y, pixels[y * size + x]);
            }
            RenderSystem.bindTextureForSetup(texture);
            image.upload(0, 0, 0, 0, 0, size, size, true, false, false, false);
        }
        return texture;
    }

    @Override
    public void close() {
        closed = true;
        entries.values().forEach(Entry::release);
        entries.clear();
    }

    private static final class Entry {
        private long revision;
        private int[] pendingPixels;
        private final MapTerrainTransition transition = new MapTerrainTransition();
        private int texture = -1;
        private boolean inspected;
        private boolean localPending;
        private boolean incoming;
        private boolean requested;
        private boolean rebuild;
        private long requestDue;

        void release() {
            transition.clear();
            if (texture != -1) {
                TextureUtil.releaseTextureId(texture);
                texture = -1;
            }
        }
    }
}
