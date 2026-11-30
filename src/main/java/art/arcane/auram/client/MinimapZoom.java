package art.arcane.auram.client;

public final class MinimapZoom {
    public static final double EXTRA_WIDE_ZOOM = 0.5;
    public static final int STOCK_TEXTURE_CHUNKS = 17;
    private static final double STOCK_WIDEST_ZOOM = 1.0;
    // Both sizes include one guard chunk on each side for movement between uploads.
    private static final int WIDE_TEXTURE_CHUNKS = 31;

    private MinimapZoom() {}

    public static double easeOut(double progress) {
        // Normalize the exponential so the last interpolated sample meets the exact target.
        return (1.0 - Math.pow(2.0, -10.0 * progress)) / (1.0 - 1.0 / 1024.0);
    }

    public static double keyTarget(double currentTarget, boolean zoomIn, double stockTarget) {
        if (zoomIn && currentTarget < STOCK_WIDEST_ZOOM) {
            return STOCK_WIDEST_ZOOM;
        }
        if (!zoomIn && currentTarget <= STOCK_WIDEST_ZOOM) {
            return EXTRA_WIDE_ZOOM;
        }
        return stockTarget;
    }

    public static boolean blurTerrain(boolean configured, int size, double guiScale, float zoom) {
        // The terrain covers 224 blocks at 1x zoom, independent of the backing texture's guard band.
        return configured && size * guiScale * zoom < 224;
    }

    public static int textureChunks(float displayedZoom, double targetZoom) {
        return displayedZoom < STOCK_WIDEST_ZOOM || targetZoom < STOCK_WIDEST_ZOOM
                ? WIDE_TEXTURE_CHUNKS : STOCK_TEXTURE_CHUNKS;
    }
}
