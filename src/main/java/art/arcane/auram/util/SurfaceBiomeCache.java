package art.arcane.auram.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;

import java.util.function.Function;

/** One surface pass. A quart tile is uniform only if all vanilla and Puffish sample corners agree. */
public final class SurfaceBiomeCache implements Function<BlockPos, Holder<Biome>> {
    private static final int TILE_SIDE = 4;
    private static final int SAMPLE_SIDE = TILE_SIDE + 2;
    private static final byte UNIFORM = 1;
    private static final byte MIXED = 2;

    private final BiomeManager.NoiseBiomeSource source;
    private final Function<BlockPos, Holder<Biome>> original;
    private final int firstX;
    private final int firstY;
    private final int firstZ;
    private final int height;
    private final Holder<Biome>[] samples;
    private final byte[] tiles;

    @SuppressWarnings("unchecked")
    public SurfaceBiomeCache(ChunkPos pos, LevelHeightAccessor bounds, BiomeManager.NoiseBiomeSource source,
                             Function<BlockPos, Holder<Biome>> original) {
        this.source = source;
        this.original = original;
        firstX = QuartPos.fromBlock(pos.getMinBlockX());
        firstY = QuartPos.fromBlock(bounds.getMinBuildHeight());
        firstZ = QuartPos.fromBlock(pos.getMinBlockZ());
        height = QuartPos.fromBlock(bounds.getMaxBuildHeight() - 1) - firstY + 1;
        samples = (Holder<Biome>[]) new Holder<?>[SAMPLE_SIDE * SAMPLE_SIDE * (height + 2)];
        tiles = new byte[TILE_SIDE * TILE_SIDE * height];
    }

    @Override
    public Holder<Biome> apply(BlockPos pos) {
        int tileX = QuartPos.fromBlock(pos.getX()) - firstX;
        int tileY = QuartPos.fromBlock(pos.getY()) - firstY;
        int tileZ = QuartPos.fromBlock(pos.getZ()) - firstZ;
        if ((tileX | tileY | tileZ) < 0 || tileX >= TILE_SIDE || tileZ >= TILE_SIDE || tileY >= height) {
            return original.apply(pos);
        }

        int tile = (tileY * TILE_SIDE + tileZ) * TILE_SIDE + tileX;
        if (tiles[tile] == MIXED) return original.apply(pos);
        Holder<Biome> center = sample(tileX, tileY, tileZ);
        if (tiles[tile] == UNIFORM) return center;

        for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (sample(tileX + dx, tileY + dy, tileZ + dz) != center) {
                        tiles[tile] = MIXED;
                        return original.apply(pos);
                    }
                }
            }
        }
        tiles[tile] = UNIFORM;
        return center;
    }

    private Holder<Biome> sample(int tileX, int tileY, int tileZ) {
        int index = ((tileY + 1) * SAMPLE_SIDE + tileZ + 1) * SAMPLE_SIDE + tileX + 1;
        Holder<Biome> cached = samples[index];
        if (cached == null) {
            cached = source.getNoiseBiome(firstX + tileX, firstY + tileY, firstZ + tileZ);
            samples[index] = cached;
        }
        return cached;
    }
}
