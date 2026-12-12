package art.arcane.auram.mixin.twilightforest;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import twilightforest.block.CloudBlock;

import java.util.List;

@Pseudo
@Mixin(targets = "twilightforest.client.CloudEvents", remap = false)
abstract class CloudScanMixin {
    @Shadow @Final private static List<?> RENDER_HELPER;

    @ModifyVariable(method = "clientTick", index = 17, at = @At(value = "NEW", target = "net/minecraft/core/BlockPos"), require = 1)
    private static int auram$skipCloudlessRows(int y, @Local Minecraft mc, @Local(index = 10) int floorY,
            @Local(index = 12) int radius, @Local(index = 13) int distance,
            @Local(index = 14) int z, @Local(index = 15) int x) {
        if ((y & 15) != 0 && y != floorY - radius) return y;

        LevelChunk chunk = mc.level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk != null && !chunk.isOutsideBuildHeight(y)) {
            LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
            if (section.maybeHas(state -> state.getBlock() instanceof CloudBlock)) return y;
        }
        // Process the final row so the next section's first candidate sees its actual blocker.
        return Math.min(y | 15, floorY + distance + radius - 1);
    }

    @Inject(method = "clientTick", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/util/RandomSource;create(J)Lnet/minecraft/util/RandomSource;"), cancellable = true, require = 1)
    private static void auram$skipUnusedParticleColumns(CallbackInfo ci) {
        for (int i = 0; i < RENDER_HELPER.size(); i++) {
            if (((CloudPrecipitationAccess) RENDER_HELPER.get(i)).auram$precipitation() == Biome.Precipitation.RAIN) return;
        }
        ci.cancel();
    }
}
