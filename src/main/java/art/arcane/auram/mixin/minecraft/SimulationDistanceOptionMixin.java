package art.arcane.auram.mixin.minecraft;

import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(Options.class)
abstract class SimulationDistanceOptionMixin {
    @ModifyArgs(method = "<init>", require = 1,
            slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=options.simulationDistance")),
            at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/client/OptionInstance;<init>("
                    + "Ljava/lang/String;Lnet/minecraft/client/OptionInstance$TooltipSupplier;"
                    + "Lnet/minecraft/client/OptionInstance$CaptionBasedToString;Lnet/minecraft/client/OptionInstance$ValueSet;"
                    + "Ljava/lang/Object;Ljava/util/function/Consumer;)V"))
    private void auram$allowTwoChunkSimulation(Args args) {
        OptionInstance.IntRange range = args.get(3);
        args.set(3, new OptionInstance.IntRange(2, range.maxInclusive()));
        args.set(4, 2);
    }
}
