package art.arcane.auram.weather;

record WeatherAnomaly(int x, int z, int radius, long expiresAt, float humidity, float pressure,
                     float windX, float windZ) {
    boolean includes(int chunkX, int chunkZ, long gameTime) {
        return gameTime < expiresAt && Math.abs(x - chunkX) <= radius && Math.abs(z - chunkZ) <= radius;
    }
}
