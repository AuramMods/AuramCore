package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.BetterSnowyBiomeFills;
import art.arcane.auram.util.BiomeFillBounds;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Predicate;

@Mixin(FillBiomeCommand.class)
public abstract class FillBiomeCommandMixin {
    @Unique private static final org.slf4j.Logger AURAM_SNOW_LOG = LogUtils.getLogger();

    @WrapMethod(method = "fill")
    private static int auram$deferSnowyBiomeFill(CommandSourceStack source, BlockPos from, BlockPos to,
                                               Holder.Reference<Biome> biome, Predicate<Holder<Biome>> filter,
                                               Operation<Integer> original) {
        if (!BetterSnowyBiomeFills.capturing() || Math.abs(from.getX() - to.getX()) > 8
                || Math.abs(from.getZ() - to.getZ()) > 8) {
            return original.call(source, from, to, biome, filter);
        }
        BlockPos start = from.immutable();
        BlockPos end = to.immutable();
        BetterSnowyBiomeFills.enqueue(source.getLevel(), start, end, replay -> {
            try {
                original.call(replay, start, end, biome, filter);
            } catch (Exception failure) {
                // The original scheduled function silently handles failed commands.
                AURAM_SNOW_LOG.debug("Deferred Better Snowy Biomes fill failed at {} through {}", start, end, failure);
            }
        });
        return 0;
    }

    @Redirect(method = "fill", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/ServerLevel;getChunk(IILnet/minecraft/world/level/chunk/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;"))
    private static ChunkAccess auram$readReadyBiomeChunk(ServerLevel level, int x, int z, ChunkStatus status, boolean create) {
        if (BetterSnowyBiomeFills.replaying(level)) return level.getChunkSource().getChunkNow(x, z);
        return level.getChunk(x, z, status, create);
    }

    @Redirect(method = "fill", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/chunk/ChunkAccess;fillBiomesFromNoise(Lnet/minecraft/world/level/biome/BiomeResolver;Lnet/minecraft/world/level/biome/Climate$Sampler;)V"))
    private static void auram$boundCommandRewrite(ChunkAccess chunk, BiomeResolver resolver, Climate.Sampler sampler,
                                                CommandSourceStack source, BlockPos from, BlockPos to,
                                                Holder.Reference<Biome> biome, Predicate<Holder<Biome>> filter) {
        // Preserve vanilla's resolver, chunk validation, result count, dirty
        // marking and resendBiomesForChunks call. Only constrain this rewrite.
        BiomeFillBounds.fill(chunk, resolver, sampler, from.getY(), to.getY());
    }
}
