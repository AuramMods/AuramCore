package art.arcane.auram.util;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Bounded interpolation setup shared only inside one structure operation. */
public final class TerrainBatch implements AutoCloseable {
    private static final int LIMIT=16;
    private static final ThreadLocal<TerrainBatch> ACTIVE=new ThreadLocal<>();
    private final NoiseBasedChunkGenerator generator;
    private final LevelHeightAccessor height;
    private final RandomState state;
    private final boolean dense;
    private final int width;
    private final int minBuildHeight,buildHeight;
    private boolean closed;
    // Most structure-start passes never project a jigsaw onto terrain.
    private Long2ObjectLinkedOpenHashMap<Cell> cells;
    private Set<Holder<Biome>> possibleBiomes;
    private Climate.Sampler biomeScanSampler;
    private int scannedBiomePositions;

    public TerrainBatch(NoiseBasedChunkGenerator generator,LevelHeightAccessor height,RandomState state,boolean dense) {
        this.generator=generator;this.height=height;this.state=state;this.dense=dense;
        width=generator.generatorSettings().value().noiseSettings().getCellWidth();
        minBuildHeight=height.getMinBuildHeight();buildHeight=height.getHeight();
    }

    public boolean matches(ChunkGenerator generator,LevelHeightAccessor height,RandomState state) {
        return !closed && this.generator==generator && this.height==height && this.state==state
                && minBuildHeight==height.getMinBuildHeight() && buildHeight==height.getHeight();
    }

    public static <T> T scoped(ChunkGenerator generator,LevelHeightAccessor height,RandomState state,boolean dense,Supplier<T> action) {
        if(generator.getClass()!=NoiseBasedChunkGenerator.class) return action.get();
        TerrainBatch previous=ACTIVE.get();
        try(TerrainBatch batch=new TerrainBatch((NoiseBasedChunkGenerator)generator,height,state,dense)) {
            ACTIVE.set(batch);
            try { return action.get(); }
            finally { if(previous==null) ACTIVE.remove(); else ACTIVE.set(previous); }
        }
    }

    public static int queryHeight(ChunkGenerator generator,int x,int z,Heightmap.Types type,LevelHeightAccessor height,RandomState state) {
        TerrainBatch batch=current(generator,height,state);
        return batch!=null ? batch.height(x,z,type) : generator.getBaseHeight(x,z,type,height,state);
    }

    public static TerrainBatch current(ChunkGenerator generator,LevelHeightAccessor height,RandomState state) {
        TerrainBatch batch=ACTIVE.get();
        return batch!=null && batch.matches(generator,height,state) ? batch : null;
    }

    public boolean intersectsBiomes(ChunkPos pos, Predicate<Holder<Biome>> validBiome) {
        if (possibleBiomes == null) possibleBiomes = new HashSet<>();
        for (Holder<Biome> biome : possibleBiomes) {
            if (validBiome.test(biome)) return true;
        }
        return TerraBlenderRegions.duringFill(() -> scanBiomes(pos, validBiome));
    }

    private boolean scanBiomes(ChunkPos pos, Predicate<Holder<Biome>> validBiome) {
        int minX = QuartPos.fromSection(pos.x);
        int minZ = QuartPos.fromSection(pos.z);
        int minY = QuartPos.fromBlock(minBuildHeight - 1);
        int maxY = QuartPos.fromBlock(height.getMaxBuildHeight() - 1);
        int quartHeight = maxY - minY + 1;
        int startY = Math.max(minY, Math.min(maxY, QuartPos.fromBlock(generator.getSeaLevel())));
        var biomeSource = generator.getBiomeSource();
        if (biomeScanSampler == null) {
            biomeScanSampler = biomeSource.getClass() == MultiNoiseBiomeSource.class
                    ? StructureClimateColumns.forChunk(state, pos) : state.sampler();
        }
        while (scannedBiomePositions < 16 * quartHeight) {
            int index = scannedBiomePositions++;
            int quartX = minX + ((index + 2) & 3);
            int quartZ = minZ + (((index / 4) + 2) & 3);
            int quartY = minY + ((startY - minY + index / 16) % quartHeight);
            Holder<Biome> biome = biomeSource.getNoiseBiome(quartX, quartY, quartZ, biomeScanSampler);
            if (possibleBiomes.add(biome) && validBiome.test(biome)) return true;
        }
        return false;
    }

    private Cell cell(int x,int z) {
        return cell(x, z, Integer.MAX_VALUE);
    }

    private Cell cell(int x, int z, int topY) {
        return cell(x, z, Integer.MIN_VALUE, topY);
    }

    private Cell cell(int x, int z, int bottomY, int topY) {
        if(closed) throw new IllegalStateException("Terrain batch is closed");
        if(height.getMinBuildHeight()!=minBuildHeight || height.getHeight()!=buildHeight) return null;
        long key=ChunkPos.asLong(Math.floorDiv(x,width),Math.floorDiv(z,width));
        if(cells==null) cells=new Long2ObjectLinkedOpenHashMap<>();
        Cell cached=cells.getAndMoveToLast(key);
        if (cached != null && cached.terrain.covers(bottomY, topY)) return cached;
        // A later wider query replaces the bounded sampler with a full one.
        TerrainCell terrain = TerrainCell.open(generator, x, z, height, state,
                cached == null ? bottomY : Integer.MIN_VALUE, cached == null ? topY : Integer.MAX_VALUE);
        if (terrain == null) return null;
        if (cached != null) cached.terrain.close();
        else if (cells.size() == LIMIT) cells.removeFirst().terrain.close();
        Cell created=new Cell(terrain);
        cells.putAndMoveToLast(key,created);
        return created;
    }

    public int height(int x,int z,Heightmap.Types type) {
        Cell cell=cell(x,z);
        if(cell==null) return generator.getBaseHeight(x,z,type,height,state);
        int index=Math.floorMod(x,width)*width+Math.floorMod(z,width);
        if(!dense) {
            if (cell.lastHeightmap != type || cell.lastIndex != index) {
                cell.lastHeight = cell.terrain.height(x,z,type,height.getMinBuildHeight());
                cell.lastHeightmap = type;
                cell.lastIndex = index;
            }
            return cell.lastHeight;
        }
        int[] heights=cell.heights.computeIfAbsent(type,t->cell.terrain.heights(t,height.getMinBuildHeight()));
        return heights[index];
    }

    /** The batch owns this cell. Use it immediately without closing it. */
    public TerrainCell borrowCell(int x, int z) {
        return borrowCell(x, z, Integer.MAX_VALUE);
    }

    public TerrainCell borrowCell(int x, int z, int topY) {
        Cell cell = cell(x, z, topY);
        return cell == null ? null : cell.terrain;
    }

    public TerrainCell borrowCell(int x, int z, int bottomY, int topY) {
        Cell cell = cell(x, z, bottomY, topY);
        return cell == null ? null : cell.terrain;
    }

    public BlockState state(int x,int y,int z) {
        return state(x, y, z, Integer.MAX_VALUE);
    }

    public BlockState state(int x, int y, int z, int topY) {
        Cell cell = cell(x, z, topY);
        return cell==null ? generator.getBaseColumn(x,z,height,state).getBlock(y) : cell.terrain.state(x,y,z);
    }

    public NoiseColumn column(int x,int z) {
        Cell cell=cell(x,z);
        return cell==null ? generator.getBaseColumn(x,z,height,state) : cell.terrain.column(x,z);
    }

    @Override public void close() {
        if(closed) return;
        closed=true;
        if(cells!=null) {
            for(Cell cell:cells.values()) cell.terrain.close();
            cells.clear();
        }
    }

    private static final class Cell {
        final TerrainCell terrain;
        final EnumMap<Heightmap.Types,int[]> heights=new EnumMap<>(Heightmap.Types.class);
        Heightmap.Types lastHeightmap;
        int lastIndex;
        int lastHeight;
        Cell(TerrainCell terrain) { this.terrain=terrain; }
    }
}
