package art.arcane.auram.mixin.distanthorizons;

import art.arcane.auram.map.DimensionMapPolicy;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.generation.queues.LodRequestModule", remap = false)
abstract class RestrictedLodRequestsMixin {
    @Unique private volatile ResourceLocation auram$dimension;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$rememberDimension(@Coerce Object dhLevel, @Coerce Object listener,
                                        @Coerce Object provider, Supplier<?> state, CallbackInfo ci) {
        try {
            Object wrapper = dhLevel.getClass().getMethod("getLevelWrapper").invoke(dhLevel);
            if (wrapper != null && wrapper.getClass().getMethod("getWrappedMcObject").invoke(wrapper) instanceof Level level) {
                auram$dimension = level.dimension().location();
            }
        } catch (ReflectiveOperationException ignored) {
            // The wrapper belongs to the optional Distant Horizons runtime.
        }
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/seibel/distanthorizons/core/file/fullDatafile/GeneratedFullDataSourceProvider$IOnWorldGenCompleteListener;shouldDoWorldGen()Z"))
    private boolean auram$restrictDistantGeneration(boolean shouldGenerate) {
        // Use DH's stop/start path so its own request queue closes and releases work.
        return shouldGenerate && !DimensionMapPolicy.blocked(auram$dimension);
    }
}
