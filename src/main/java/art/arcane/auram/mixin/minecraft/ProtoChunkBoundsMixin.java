package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.WorldgenToggles;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkAccess.class)
public abstract class ProtoChunkBoundsMixin implements LevelHeightAccessor {
    @Shadow @Final protected LevelHeightAccessor levelHeightAccessor;
    @Shadow @Final protected LevelChunkSection[] sections;
    @Unique private boolean auram$fixedBounds;
    @Unique private int auram$minBuildHeight;
    @Unique private int auram$buildHeight;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$rememberBuildBounds(CallbackInfo callback) {
        if (getClass().equals(ProtoChunk.class) && levelHeightAccessor.getClass().equals(ServerLevel.class)) {
            auram$minBuildHeight = levelHeightAccessor.getMinBuildHeight();
            auram$buildHeight = levelHeightAccessor.getHeight();
            auram$fixedBounds = true;
        }
    }

    @WrapOperation(method = "getMinBuildHeight", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/LevelHeightAccessor;getMinBuildHeight()I"))
    private int auram$minBuildHeight(LevelHeightAccessor accessor, Operation<Integer> original) {
        return auram$fixedBounds && WorldgenToggles.protoChunkBounds ? auram$minBuildHeight : original.call(accessor);
    }

    @WrapOperation(method = "getHeight()I", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/LevelHeightAccessor;getHeight()I"))
    private int auram$buildHeight(LevelHeightAccessor accessor, Operation<Integer> original) {
        return auram$fixedBounds && WorldgenToggles.protoChunkBounds ? auram$buildHeight : original.call(accessor);
    }

    @Override
    public int getSectionsCount() {
        return auram$fixedBounds && WorldgenToggles.protoChunkBounds
                ? sections.length : getMaxSection() - getMinSection();
    }
}
