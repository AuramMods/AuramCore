package art.arcane.auram.mixin.weather;

import art.arcane.auram.mixin.minecraft.BiomeManagerAccess;
import art.arcane.auram.util.SurfaceBiomeSampler;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.orecruncher.dsurround.processing.scanner.BiomeScanner", remap = false)
abstract class AmbienceBiomeScannerMixin {
    @Unique private BiomeManager auram$manager;
    @Unique private SurfaceBiomeSampler auram$sampler;
    @Unique private int auram$queries;
    @Unique private long auram$begin;
    @Unique private String auram$mode = "stock";

    @Inject(method = "tick", at = @At("HEAD"))
    private void auram$prepareSurvey(long tick, CallbackInfo ci) {
        if (tick % 4 != 0) return;
        var file = java.nio.file.Path.of("bliss-vapor-input");
        try {auram$mode = java.nio.file.Files.exists(file) ? java.nio.file.Files.readString(file).trim() : "stock";}
        catch (java.io.IOException ex) { throw new RuntimeException(ex); }
        auram$queries = 0;
        auram$begin = System.nanoTime();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void auram$finishSurvey(long tick, CallbackInfo ci) {
        if (tick % 4 == 0 && auram$queries > 0)
            System.out.printf("QA_SURVEY %s count=%d ns=%d epochMs=%d%n", auram$mode, auram$queries, System.nanoTime() - auram$begin,System.currentTimeMillis());
    }

    @WrapOperation(method = "resolveBiome", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/biome/BiomeManager;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"))
    private Holder<Biome> auram$readSurveyBiome(BiomeManager manager, BlockPos position, Operation<Holder<Biome>> original) {
        auram$queries++;
        if (auram$mode.equals("stock") || manager.getClass() != BiomeManager.class)
            return original.call(manager, position);
        if (auram$manager != manager) {
            var access = (BiomeManagerAccess) manager;
            auram$sampler = new SurfaceBiomeSampler(access.auram$biomeZoomSeed(), access.auram$noiseBiomeSource());
            auram$manager = manager;
        }
        var result = auram$sampler.apply(position);
        if (auram$mode.equals("proof") && result != original.call(manager, position))
            throw new AssertionError("Biome survey differs at " + position);
        return result;
    }
}
