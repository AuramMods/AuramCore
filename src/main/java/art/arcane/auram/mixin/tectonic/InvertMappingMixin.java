package art.arcane.auram.mixin.tectonic;

import art.arcane.auram.util.NoiseMappingScope;
import art.arcane.auram.util.RouterInterning;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = RouterInterning.TECTONIC_INVERT, remap = false)
public abstract class InvertMappingMixin {
    @Redirect(method = {"mapAll", "m_207456_"}, remap = false, at = @At(value = "INVOKE", remap = true, target =
            "Lnet/minecraft/world/level/levelgen/DensityFunction;mapAll(Lnet/minecraft/world/level/levelgen/DensityFunction$Visitor;)Lnet/minecraft/world/level/levelgen/DensityFunction;"))
    private DensityFunction auram$mapCanonicalInvertChild(DensityFunction child, DensityFunction.Visitor visitor) {
        return NoiseMappingScope.canonicalChild(child, visitor);
    }
}
