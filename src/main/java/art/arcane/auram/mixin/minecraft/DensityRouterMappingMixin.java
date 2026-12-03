package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.NoiseMappingScope;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(NoiseRouter.class)
public abstract class DensityRouterMappingMixin {
    @Redirect(method = "mapAll", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/levelgen/DensityFunction;mapAll(Lnet/minecraft/world/level/levelgen/DensityFunction$Visitor;)Lnet/minecraft/world/level/levelgen/DensityFunction;"))
    private DensityFunction auram$mapCanonicalRoot(DensityFunction source, DensityFunction.Visitor visitor) {
        DensityFunction cached = NoiseMappingScope.rememberedWrapper(source, visitor);
        return cached != null ? cached
                : NoiseMappingScope.rememberWrapper(source, visitor, NoiseMappingScope.canonicalChild(source, visitor));
    }
}
