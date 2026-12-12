package art.arcane.auram.mixin.embeddium;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.gui.SodiumGameOptionPages", remap = false)
abstract class SimulationDistanceSliderMixin {
    // Embeddium 0.3.31 builds the simulation slider in this lambda with its own minimum.
    @ModifyConstant(method = "lambda$general$3", constant = @Constant(intValue = 5), require = 1)
    private static int auram$lowerSimulationDistanceMinimum(int minimum) {
        return 2;
    }
}
