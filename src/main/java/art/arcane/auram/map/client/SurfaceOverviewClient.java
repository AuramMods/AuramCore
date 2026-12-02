package art.arcane.auram.map.client;

import art.arcane.auram.client.MinimapFeather;
import art.arcane.auram.map.SurfaceMapNetwork;
import art.arcane.auram.map.SurfaceMapView;
import art.arcane.auram.map.SurfaceOverview;
import art.arcane.auram.map.SurfaceOverviewCache;
import art.arcane.auram.map.SurfaceTile;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftbchunks.client.map.MapManager;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.ui.GuiHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
    private int minimapTexture = -1;
    private int minimapX;
    private int minimapZ;
    private int minimapSpan;
    private long rasterVersion;
    private long minimapVersion = -1;
    private long minimapUploaded;
    private boolean minimapHasPixels;

    SurfaceOverviewClient(Path root) {
        cache = new SurfaceOverviewCache(root);
    }

    private void prepare(SurfaceMapView bounds, int detail, MapDimension dimension, long now) {
        var minecraft = Minecraft.getInstance();
        var connection = minecraft.getConnection();
        boolean remote = connection != null && SurfaceMapNetwork.supportsOverview(connection.getConnection());
        if (!bounds.equals(view) || level != detail) {
            view = bounds;
            level = detail;
            var keys = new LinkedHashSet<SurfaceOverview.Key>();
            var parents = new ArrayList<SurfaceOverview.Key>();
            // Keep every resident parent in range ahead of uncached requests. A large viewport at
            // the new zoom can otherwise fill the cache with children and evict its own fallback.
            for (int lod = detail + 1; lod <= SurfaceOverview.MAX_LEVEL; lod++) {
                SurfaceOverview.keys(view, lod).stream().filter(SurfaceOverview.Key::valid).forEachOrdered(parents::add);
            }
            parents.stream().filter(entries::containsKey).forEachOrdered(keys::add);
            var detailed = SurfaceOverview.keys(view, detail);
            detailed.stream().filter(SurfaceOverview.Key::valid)
                    .limit(MAX_RESIDENT - keys.size()).forEachOrdered(keys::add);
            parents.stream().filter(key -> !keys.contains(key))
                    .limit(MAX_RESIDENT - keys.size()).toList().forEach(keys::add);
            visible = List.copyOf(keys);
        }
        // Touch the working set before inserting misses so panning cannot stale-evict a drawn parent.
        for (var key : visible) entries.get(key);
        var requests = new ArrayList<SurfaceMapNetwork.OverviewStamp>();
        int awaiting = 0;
        if (remote) {
            for (var key : visible) {
                var entry = entries.get(key);
                if (entry != null && entry.requested && now - entry.requestDue < 0) awaiting++;
            }
        }
        for (var key : visible) {
            if (covers(dimension, key, now)) continue;
            var entry = entries.computeIfAbsent(key, ignored -> new Entry());
            if (!entry.inspected && !entry.localPending && localReads.get() < MAX_LOCAL_READS) {
                queueLocal(minecraft, key, entry, (!remote && key.level() == detail) || entry.rebuild);
            }
            if (remote && key.level() == detail && entry.inspected && !entry.incoming
                    && awaiting < SurfaceMapNetwork.MAX_OVERVIEW_REQUESTS && now - entry.requestDue >= 0) {
                requests.add(new SurfaceMapNetwork.OverviewStamp(key, entry.revision));
                entry.requested = true;
                entry.requestDue = now + RETRY;
                awaiting++;
            }
        }
        if (!requests.isEmpty()) SurfaceMapNetwork.fetchOverview(new SurfaceMapNetwork.OverviewFetch(bounds, requests));
        while (entries.size() > MAX_RESIDENT) {
            var oldest = entries.entrySet().iterator();
            oldest.next().getValue().release();
            oldest.remove();
            rasterVersion++;
        }
    }

    void draw(GuiGraphics graphics, SurfaceMapView bounds, int detail, double pixelsPerBlock,
              double originX, double originZ, int shade) {
        var dimension = MapDimension.getCurrent().orElse(null);
        if (dimension == null || !dimension.dimension.location().equals(bounds.dimension())) return;
        long now = System.nanoTime();
        prepare(bounds, detail, dimension, now);
        int uploads = 0;
        var tint = Color4I.rgba(shade, shade, shade, 255);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        // Farther down the pyramid first. The detailed FTB regions are drawn over these quads.
        for (int lod = SurfaceOverview.MAX_LEVEL; lod >= detail; lod--) {
            for (var key : visible) {
                if (key.level() != lod) continue;
                var entry = entries.get(key);
                if (entry == null || entry.pixels == null || covers(dimension, key, now)) continue;
                if (entry.dirty && !entry.transition.active(now) && uploads < UPLOADS_PER_FRAME) {
                    boolean fresh = entry.texture == -1;
                    entry.transition.begin(entry.texture, fresh ? entry.start(now) : now);
                    entry.texture = texture(entry.pixels);
                    entry.dirty = false;
                    uploads++;
                }
                if (entry.texture == -1) continue;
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
    }

    private static boolean covers(MapDimension dimension, SurfaceOverview.Key key, long now) {
        int x = key.minX() * SurfaceTile.CHUNKS;
        int z = key.minZ() * SurfaceTile.CHUNKS;
        int endX = x + key.span() * SurfaceTile.CHUNKS;
        int endZ = z + key.span() * SurfaceTile.CHUNKS;
        synchronized (dimension.getManager().lock) {
            var regions = dimension.getRegions();
            for (int row = z; row < endZ; row = (Math.floorDiv(row, 32) + 1) * 32) {
                int rz = Math.floorDiv(row, 32);
                for (int column = x; column < endX; column = (Math.floorDiv(column, 32) + 1) * 32) {
                    int rx = Math.floorDiv(column, 32);
                    var region = regions.get(XZ.of(rx, rz));
                    if (region == null || !((MapRegionSurfaceAccess) region).auram$coversChunks(column, row,
                            Math.min(endX, (rx + 1) * 32), Math.min(endZ, (rz + 1) * 32), now)) return false;
                }
            }
        }
        return true;
    }

    void drawMinimap(MapDimension dimension, int x, int z, int span, MapChunkFade detailed, long now, Runnable draw) {
        if (detailed.covers(x, z, x + span, z + span, now)) {
            draw.run();
            return;
        }
        var bounds = FtbChunksSurface.fullscreenView(dimension.dimension.location(), x * 16D, z * 16D, span * 16D, span * 16D);
        prepare(bounds, 1, dimension, now);
        if (minimapVersion != rasterVersion || x != minimapX || z != minimapZ || span != minimapSpan) {
            rebuildMinimap(x, z, span, detailed, now);
        }
        if (!minimapHasPixels) {
            draw.run();
            return;
        }
        int previous = RenderSystem.getShaderTexture(4);
        RenderSystem.setShaderTexture(4, minimapTexture);
        MinimapFeather.setOverviewFadeTime(MapChunkFade.fraction(now - minimapUploaded));
        try {
            draw.run();
        } finally {
            RenderSystem.setShaderTexture(4, previous);
        }
    }

    void invalidateMinimap() {
        minimapVersion = -1;
    }

    private void rebuildMinimap(int minX, int minZ, int span, MapChunkFade detailed, long now) {
        if (span != minimapSpan && minimapTexture != -1) {
            TextureUtil.releaseTextureId(minimapTexture);
            minimapTexture = -1;
        }
        minimapX = minX;
        minimapZ = minZ;
        minimapSpan = span;
        minimapVersion = rasterVersion;
        minimapUploaded = now;
        minimapHasPixels = false;

        // An overview texel covers at least two blocks. Compose at that resolution, using
        // cached parents for holes, and encode each source tile's age alongside its RGB.
        int size = span * 8;
        var samples = new Entry[SurfaceOverview.MAX_LEVEL];
        var age = new int[samples.length];
        try (var image = new NativeImage(size, size, true)) {
            for (int z = 0; z < span; z++) {
                for (int x = 0; x < span; x++) {
                    int chunkX = minX + x;
                    int chunkZ = minZ + z;
                    if (detailed.covers(chunkX, chunkZ, chunkX + 1, chunkZ + 1, now)) continue;
                    boolean available = false;
                    for (int index = 0; index < samples.length; index++) {
                        int lod = index + 1;
                        int chunks = SurfaceTile.CHUNKS << lod;
                        var key = new SurfaceOverview.Key(view.dimension(), lod, Math.floorDiv(chunkX, chunks),
                                Math.floorDiv(chunkZ, chunks));
                        var entry = entries.get(key);
                        samples[index] = entry;
                        if (entry != null && entry.pixels != null) {
                            age[index] = 1 + (int) (254 * MapChunkFade.fraction(now - entry.start(now)));
                            available = true;
                        }
                    }
                    if (!available) continue;
                    for (int dz = 0; dz < 8; dz++) {
                        for (int dx = 0; dx < 8; dx++) {
                            int blockX = chunkX * 16 + dx * 2;
                            int blockZ = chunkZ * 16 + dz * 2;
                            for (int index = 0; index < samples.length; index++) {
                                var entry = samples[index];
                                if (entry == null || entry.pixels == null) continue;
                                int sx = (blockX >> (index + 1)) & (SurfaceOverview.SIZE - 1);
                                int sz = (blockZ >> (index + 1)) & (SurfaceOverview.SIZE - 1);
                                int color = entry.pixels[sz * SurfaceOverview.SIZE + sx];
                                if ((color >>> 24) != 0) {
                                    image.setPixelRGBA(x * 8 + dx, z * 8 + dz, (color & 0xffffff) | age[index] << 24);
                                    minimapHasPixels = true;
                                    break;
                                }
                            }
                        }
                    }
                }
            }
            if (minimapHasPixels) {
                if (minimapTexture == -1) minimapTexture = FTBChunksClient.INSTANCE.generateTextureId(size, size);
                RenderSystem.bindTextureForSetup(minimapTexture);
                image.upload(0, 0, 0, false);
            }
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
                entry.pixels = pixels;
                entry.dirty = true;
                rasterVersion++;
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
            // A coarse texel is either terrain or empty. Filtering across that boundary leaks color into empty space.
            image.upload(0, 0, 0, 0, 0, size, size, false, true, false, false);
        }
        return texture;
    }

    @Override
    public void close() {
        closed = true;
        if (minimapTexture != -1) TextureUtil.releaseTextureId(minimapTexture);
        entries.values().forEach(Entry::release);
        entries.clear();
    }

    private static final class Entry {
        private long revision;
        private int[] pixels;
        private boolean dirty;
        private long started;
        private final MapTerrainTransition transition = new MapTerrainTransition();
        private int texture = -1;
        private boolean inspected;
        private boolean localPending;
        private boolean incoming;
        private boolean requested;
        private boolean rebuild;
        private long requestDue;

        long start(long now) {
            if (started == 0) started = now;
            return started;
        }

        void release() {
            transition.clear();
            if (texture != -1) {
                TextureUtil.releaseTextureId(texture);
                texture = -1;
            }
        }
    }
}
