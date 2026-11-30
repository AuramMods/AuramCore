package art.arcane.auram.map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/** Terrain inputs for FTB's renderer, using registry names so they survive registry ID changes. */
public final class SurfaceColumns {
    private static final int COUNT = SurfaceTile.CHUNK_PIXELS;
    private static final int WATER = 0x8000;
    private static final ResourceLocation PLAINS = new ResourceLocation("minecraft", "plains");
    private final short[] surfaces = new short[COUNT];
    private final ResourceLocation[] blocks = new ResourceLocation[COUNT];
    private final ResourceLocation[] biomes = new ResourceLocation[COUNT];

    static SurfaceColumns capture(ChunkAccess chunk, boolean ceiling, int logicalHeight, SurfaceSnapshot preview) {
        SurfaceColumns columns = new SurfaceColumns();
        var chunkPos = chunk.getPos();
        var pos = new BlockPos.MutableBlockPos();
        int ceilingY = Math.min(chunk.getMaxBuildHeight(), chunk.getMinBuildHeight() + logicalHeight) - 1;
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int index = z * 16 + x;
                pos.set(chunkPos.getMinBlockX() + x, 0, chunkPos.getMinBlockZ() + z);
                int top;
                if (ceiling) {
                    top = preview == null ? SurfaceSnapshot.ceilingSurface(chunk, pos, ceilingY) : preview.height(index);
                } else {
                    top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                }
                int bottom = chunk.getMinBuildHeight();
                int waterY = Integer.MIN_VALUE;
                var block = Blocks.AIR;
                int y;
                for (y = top; y >= bottom; y--) {
                    var state = chunk.getBlockState(pos.setY(y));
                    if (state.getFluidState().getType().isSame(Fluids.WATER)) {
                        if (waterY == Integer.MIN_VALUE) {
                            waterY = y;
                            if (!ceiling) y = Math.min(y, chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) + 1);
                        }
                    } else if (state.blocksMotion() || !state.getFluidState().isEmpty()) {
                        block = state.getBlock();
                        break;
                    }
                }
                boolean wet = waterY != Integer.MIN_VALUE;
                int biomeY = Math.max(bottom, wet ? waterY : y);
                var biome = chunk.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(biomeY),
                        QuartPos.fromBlock(pos.getZ()));
                columns.set(index, Math.max(bottom, y), wet, BuiltInRegistries.BLOCK.getKey(block),
                        biome.unwrapKey().map(key -> key.location()).orElse(PLAINS));
            }
        }
        return columns;
    }

    void set(int index, int height, boolean wet, ResourceLocation block, ResourceLocation biome) {
        surfaces[index] = (short) (height & 0x7FFF | (wet ? WATER : 0));
        blocks[index] = block;
        biomes[index] = biome;
    }

    public int height(int index) {
        return (short) (surfaces[index] << 1) >> 1;
    }

    public boolean water(int index) {
        return (surfaces[index] & WATER) != 0;
    }

    public ResourceLocation block(int index) {
        return blocks[index];
    }

    public ResourceLocation biome(int index) {
        return biomes[index];
    }

    boolean sameAs(SurfaceColumns other) {
        return other != null && Arrays.equals(surfaces, other.surfaces)
                && Arrays.equals(blocks, other.blocks) && Arrays.equals(biomes, other.biomes);
    }

    void write(DataOutputStream output) throws IOException {
        Map<ResourceLocation, Integer> palette = new LinkedHashMap<>();
        for (int index = 0; index < COUNT; index++) {
            palette.computeIfAbsent(blocks[index], key -> palette.size());
            palette.computeIfAbsent(biomes[index], key -> palette.size());
        }
        output.writeShort(palette.size());
        for (ResourceLocation value : palette.keySet()) output.writeUTF(value.toString());
        for (int index = 0; index < COUNT; index++) {
            output.writeShort(surfaces[index]);
            output.writeShort(palette.get(blocks[index]));
            output.writeShort(palette.get(biomes[index]));
        }
    }

    static SurfaceColumns read(DataInputStream input) throws IOException {
        int size = input.readUnsignedShort();
        if (size == 0 || size > COUNT * 2) throw new IOException("Invalid surface column palette");
        ResourceLocation[] palette = new ResourceLocation[size];
        for (int i = 0; i < size; i++) {
            palette[i] = ResourceLocation.tryParse(input.readUTF());
            if (palette[i] == null) throw new IOException("Invalid surface column registry name");
        }
        var columns = new SurfaceColumns();
        for (int index = 0; index < COUNT; index++) {
            columns.surfaces[index] = input.readShort();
            int block = input.readUnsignedShort();
            int biome = input.readUnsignedShort();
            if (block >= size || biome >= size) throw new IOException("Invalid surface column index");
            columns.blocks[index] = palette[block];
            columns.biomes[index] = palette[biome];
        }
        return columns;
    }
}
