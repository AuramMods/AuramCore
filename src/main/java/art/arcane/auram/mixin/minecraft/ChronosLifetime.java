package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.chronos.Lifetime;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

@Mixin({Entity.class, BlockEntity.class, LevelChunk.class, LevelChunkSection.class})
abstract class ChronosLifetime implements Lifetime {
    @Unique private long auram$birth;

    @Override public long auram$chronosLifetime() {
        if (auram$birth == 0) auram$birth = BIRTHS.incrementAndGet();
        return auram$birth;
    }
}
