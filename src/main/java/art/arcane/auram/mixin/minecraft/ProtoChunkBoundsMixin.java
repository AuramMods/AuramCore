package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.WorldgenToggles;
import net.minecraft.core.Registry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.blending.BlendingData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ProtoChunk.class)
public abstract class ProtoChunkBoundsMixin extends ChunkAccess {
    @Unique private boolean auram$fixedBounds;
    @Unique private int auram$minBuildHeight;
    @Unique private int auram$buildHeight;

    protected ProtoChunkBoundsMixin(ChunkPos pos, UpgradeData upgrade, LevelHeightAccessor bounds,
                                    Registry<Biome> biomes, long inhabitedTime,
                                    LevelChunkSection[] sections, BlendingData blending) {
        super(pos, upgrade, bounds, biomes, inhabitedTime, sections, blending);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$rememberBuildBounds(CallbackInfo callback) {
        if (!auram$fixedBounds && getClass().equals(ProtoChunk.class)
                && levelHeightAccessor.getClass().equals(ServerLevel.class)) {
            auram$minBuildHeight = levelHeightAccessor.getMinBuildHeight();
            auram$buildHeight = levelHeightAccessor.getHeight();
            auram$fixedBounds = true;
        }
    }

    @Override
    public int getMinBuildHeight() {
        return auram$fixedBounds && WorldgenToggles.protoChunkBounds
                ? auram$minBuildHeight : super.getMinBuildHeight();
    }

    @Override
    public int getHeight() {
        return auram$fixedBounds && WorldgenToggles.protoChunkBounds
                ? auram$buildHeight : super.getHeight();
    }

    @Override
    public int getSectionsCount() {
        return auram$fixedBounds && WorldgenToggles.protoChunkBounds
                ? sections.length : super.getSectionsCount();
    }
}
