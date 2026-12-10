package art.arcane.auram.smoke;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.List;

final class StructureBlockEntitySmoke {
    private StructureBlockEntitySmoke() {}

    static void run(ServerLevel level) {
        BlockPos position = new BlockPos(15, 70, 8);
        check(level.setBlock(position, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS), "place fixture chest");
        ChestBlockEntity liveChest = (ChestBlockEntity) level.getBlockEntity(position);
        liveChest.setCustomName(Component.literal("Structure block entity fixture"));
        liveChest.setItem(7, new ItemStack(Items.DIAMOND, 19));

        var template = new StructureTemplate();
        template.fillFromWorld(level, position, new BlockPos(1, 1, 1), false, Blocks.STRUCTURE_VOID);
        var placement = new StructurePlaceSettings().setKnownShape(true).setIgnoreEntities(true).setKeepLiquids(false);
        var liveChunk = level.getChunkAt(position);
        var neighbor = level.getChunkAt(position.east());
        var proto = new ProtoChunk(new ChunkPos(position), UpgradeData.EMPTY, level,
                level.registryAccess().registryOrThrow(Registries.BIOME), null) {
            @Override
            public void setBlockEntity(BlockEntity entity) {
                super.setBlockEntity(entity);
                // Vanilla's notification needs a level, as in the stalled worldgen stack.
                entity.setLevel(level);
                setUnsaved(false);
            }
        };
        proto.setStatus(ChunkStatus.FEATURES);
        var region = new WorldGenRegion(level, List.of(proto), ChunkStatus.FEATURES, 0);

        // The stock comparator update crosses into the neighboring live chunk.
        long chunkKey = neighbor.getPos().toLong();
        liveChunk.setUnsaved(false);
        PatchSmokeMod.forbiddenChunkLookups.add(chunkKey);
        try {
            check(template.placeInWorld(region, position, position, placement, RandomSource.create(1),
                    Block.UPDATE_CLIENTS), "place chest template in generation region");
        } finally {
            PatchSmokeMod.forbiddenChunkLookups.remove(chunkKey);
        }
        check(proto.isUnsaved(), "template notification marked the generation chunk dirty");
        check(!liveChunk.isUnsaved(), "template notification did not dirty the live chunk");
        var generatedChest = (ChestBlockEntity) region.getBlockEntity(position);
        check(generatedChest != null && generatedChest.getItem(7).is(Items.DIAMOND)
                && generatedChest.getItem(7).getCount() == 19
                && generatedChest.getName().equals(liveChest.getName()), "template preserved chest NBT");

        liveChunk.setUnsaved(false);
        liveChest.setChanged();
        check(liveChunk.isUnsaved(), "live notification still marks its chunk after template placement");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
