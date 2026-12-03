package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.NoiseMappingScope;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DensityFunctions.HolderHolder.class)
public abstract class DensityHolderMappingMixin {
    @Inject(method = "mapAll", at = @At("HEAD"), cancellable = true)
    private void auram$reuseMappedHolder(DensityFunction.Visitor visitor, CallbackInfoReturnable<DensityFunction> result) {
        var cached = NoiseMappingScope.rememberedWrapper((DensityFunction) (Object) this, visitor);
        if (cached != null) result.setReturnValue(cached);
    }

    @Redirect(method="mapAll",at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/levelgen/DensityFunction;mapAll(Lnet/minecraft/world/level/levelgen/DensityFunction$Visitor;)Lnet/minecraft/world/level/levelgen/DensityFunction;"))
    private DensityFunction auram$mapSharedInput(DensityFunction function,DensityFunction.Visitor visitor) {
        return NoiseMappingScope.shared(function,visitor);
    }

    @Redirect(method = "mapAll", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/levelgen/DensityFunction$Visitor;apply(Lnet/minecraft/world/level/levelgen/DensityFunction;)Lnet/minecraft/world/level/levelgen/DensityFunction;"))
    private DensityFunction auram$rememberMappedHolder(DensityFunction.Visitor visitor, DensityFunction mapped) {
        return NoiseMappingScope.rememberWrapper((DensityFunction) (Object) this, visitor, visitor.apply(mapped));
    }
}
