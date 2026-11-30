package art.arcane.auram.map;

import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.ticks.ProtoChunkTicks;

/** Reads map inputs from saved sections without loading a chunk or touching its POIs, entities or lighting. */
final class SavedSurfaceColumns {
    private static final Codec<PalettedContainer<BlockState>> BLOCK_STATES = PalettedContainer.codecRW(
            Block.BLOCK_STATE_REGISTRY, BlockState.CODEC, PalettedContainer.Strategy.SECTION_STATES,
            Blocks.AIR.defaultBlockState());

    private SavedSurfaceColumns() {}

    static SurfaceColumns read(ServerLevel level, ChunkPos pos, CompoundTag tag) {
        return read(level, level.registryAccess().registryOrThrow(Registries.BIOME),
                level.dimensionType().hasCeiling(), level.dimensionType().logicalHeight(), pos, tag);
    }

    static SurfaceColumns read(LevelHeightAccessor height, Registry<Biome> biomes, boolean ceiling, int logicalHeight,
                               ChunkPos pos, CompoundTag tag) {
        var status = ChunkStatus.byName(tag.getString("Status"));
        if (status == null || !status.isOrAfter(ChunkStatus.FEATURES) || !tag.contains("sections", Tag.TAG_LIST)) {
            return null;
        }
        var plains = biomes.getHolderOrThrow(Biomes.PLAINS);
        var biomeCodec = PalettedContainer.codecRO(biomes.asHolderIdMap(), biomes.holderByNameCodec(),
                PalettedContainer.Strategy.SECTION_BIOMES, plains);
        LevelChunkSection[] sections = new LevelChunkSection[height.getSectionsCount()];
        for (Tag value : tag.getList("sections", Tag.TAG_COMPOUND)) {
            CompoundTag section = (CompoundTag) value;
            int index = height.getSectionIndexFromSectionY(section.getByte("Y"));
            if (index < 0 || index >= sections.length) continue;
            var states = section.contains("block_states", Tag.TAG_COMPOUND)
                    ? BLOCK_STATES.parse(NbtOps.INSTANCE, section.getCompound("block_states")).result().orElse(null)
                    : new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY, Blocks.AIR.defaultBlockState(),
                            PalettedContainer.Strategy.SECTION_STATES);
            PalettedContainerRO<Holder<Biome>> colors = section.contains("biomes", Tag.TAG_COMPOUND)
                    ? biomeCodec.parse(NbtOps.INSTANCE, section.getCompound("biomes")).result().orElse(null)
                    : new PalettedContainer<>(biomes.asHolderIdMap(), plains, PalettedContainer.Strategy.SECTION_BIOMES);
            if (states == null || colors == null) return null;
            sections[index] = new LevelChunkSection(states, colors);
        }
        var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, sections, new ProtoChunkTicks<>(), new ProtoChunkTicks<>(),
                height, biomes, null);
        chunk.setStatus(status);
        var heightmaps = tag.getCompound("Heightmaps");
        for (var type : new Heightmap.Types[]{Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.OCEAN_FLOOR}) {
            if (heightmaps.contains(type.getSerializationKey(), Tag.TAG_LONG_ARRAY)) {
                chunk.setHeightmap(type, heightmaps.getLongArray(type.getSerializationKey()));
            }
        }
        return SurfaceColumns.capture(chunk, ceiling, logicalHeight, null);
    }
}
