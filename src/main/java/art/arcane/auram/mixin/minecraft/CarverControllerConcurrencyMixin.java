package art.arcane.auram.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.carver.CarverConfiguration;
import net.minecraft.world.level.levelgen.carver.CarvingContext;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Function;

@Mixin(ConfiguredWorldCarver.class)
public abstract class CarverControllerConcurrencyMixin {
    @Unique private static final Object AURAM_BETTER_CAVES_CONTROLLER_LOCK = new Object();

    @WrapOperation(method = "carve", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/levelgen/carver/WorldCarver;carve(Lnet/minecraft/world/level/levelgen/carver/CarvingContext;Lnet/minecraft/world/level/levelgen/carver/CarverConfiguration;Lnet/minecraft/world/level/chunk/ChunkAccess;Ljava/util/function/Function;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/Aquifer;Lnet/minecraft/world/level/ChunkPos;Lnet/minecraft/world/level/chunk/CarvingMask;)Z"))
    private boolean auram$guardBetterCavesController(WorldCarver<?> carver, CarvingContext context,
            CarverConfiguration config, ChunkAccess chunk, Function<BlockPos, Holder<Biome>> biome,
            RandomSource random, Aquifer aquifer, ChunkPos source, CarvingMask mask,
            Operation<Boolean> original) {
        if (carver.getClass().getName().equals(
                "com.yungnickyoung.minecraft.bettercaves.worldgen.BetterCavesWorldCarver")) {
            synchronized (AURAM_BETTER_CAVES_CONTROLLER_LOCK) {
                return original.call(carver, context, config, chunk, biome, random, aquifer, source, mask);
            }
        }
        return original.call(carver, context, config, chunk, biome, random, aquifer, source, mask);
    }
}
