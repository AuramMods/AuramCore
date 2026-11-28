package art.arcane.auram.weather;

record WeatherAnomaly(int x, int z, int radius, long expiresAt, float humidity, float pressure,
                     float windX, float windZ) {
    float weight(int chunkX, int chunkZ, long gameTime) {
        if (gameTime >= expiresAt) return 0;
        int dx = Math.abs(x - chunkX);
        int dz = Math.abs(z - chunkZ);
        int feather = Math.max(2, Math.min(8, (radius + 3) / 4));
        int outer = radius + feather;
        if (Math.max(dx, dz) >= outer) return 0;
        int inner = Math.max(0, radius - feather);
        if (Math.max(dx, dz) <= inner) return 1;
        // Separable interpolation feathers the edges and corners on the chunk grid.
        float width = outer - inner;
        return fade((outer - dx) / width) * fade((outer - dz) / width);
    }

    private static float fade(float strength) {
        float t = Math.min(1, strength);
        return t * t * (3 - 2 * t);
    }
}
