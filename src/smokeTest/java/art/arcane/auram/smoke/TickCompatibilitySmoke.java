package art.arcane.auram.smoke;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.UUID;

final class TickCompatibilitySmoke {
    static void run(MinecraftServer server) throws Exception {
        var level = server.overworld();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        int[] min = {-96};
        LevelHeightAccessor bounds = new LevelHeightAccessor() {
            public int getMinBuildHeight() { return min[0]; }
            public int getHeight() { return 128; }
        };
        var custom = new ProtoChunk(new ChunkPos(0, 0), UpgradeData.EMPTY, bounds, biomes, null);
        var subclass = new ProtoChunk(new ChunkPos(0, 0), UpgradeData.EMPTY, bounds, biomes, null) {};
        min[0] = -112;
        for (var chunk : new ProtoChunk[]{custom, subclass}) {
            check(chunk.getMinBuildHeight() == -112 && chunk.getHeight() == 128 && chunk.getSectionsCount() == 8);
        }
        for (var world : server.getAllLevels()) {
            var chunk = new ProtoChunk(new ChunkPos(0, 0), UpgradeData.EMPTY, world, biomes, null);
            check(chunk.getMinBuildHeight() == world.getMinBuildHeight() && chunk.getHeight() == world.getHeight()
                    && chunk.getSectionsCount() == world.getSectionsCount());
        }

        var pos = new BlockPos(8, 64, 8);
        var block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("midnight", "bogshroom_ladder"));
        var tag = TagKey.create(Registries.BLOCK, new ResourceLocation("midnight", "ladders"));
        check(block != null && block != Blocks.AIR);
        var state = block.defaultBlockState();
        var holder = block.builtInRegistryHolder();
        var tags = holder.tags().toList();
        check(state.is(Blocks.LADDER) && state.is(tag) && !Blocks.STONE.defaultBlockState().is(Blocks.LADDER));
        try {
            holder.bindTags(tags.stream().filter(t -> !t.equals(tag)).toList());
            check(!state.is(Blocks.LADDER) && !state.is(tag) && Blocks.LADDER.defaultBlockState().is(Blocks.LADDER));
        } finally {
            holder.bindTags(tags);
        }
        check(state.is(Blocks.LADDER));
        level.setBlock(pos.south(), Blocks.STONE.defaultBlockState(), 2);
        var mob = EntityType.ZOMBIE.create(level);
        mob.moveTo(pos.getX()+0.5, pos.getY(), pos.getZ()+0.5);
        level.setBlock(pos, Blocks.LADDER.defaultBlockState(), 2);
        var expected = WalkNodeEvaluator.getBlockPathTypeStatic(level, pos.mutable());
        check(mob.onClimbable());
        level.setBlock(pos, state, 2);
        var secondMob = EntityType.ZOMBIE.create(level);
        secondMob.moveTo(mob.getX(), mob.getY(), mob.getZ());
        check(secondMob.onClimbable() && expected == WalkNodeEvaluator.getBlockPathTypeStatic(level, pos.mutable()));

        var player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "CompatSelectors"));
        SelectorSmoke.semantics(player, player.createCommandSourceStack().withPermission(4));
    }

    private static void check(boolean valid) {
        if (!valid) throw new AssertionError();
    }
}
