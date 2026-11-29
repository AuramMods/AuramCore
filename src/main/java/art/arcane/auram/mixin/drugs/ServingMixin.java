package art.arcane.auram.mixin.drugs;

import art.arcane.auram.compat.drugs.DrugsProgress;
import ivorius.psychedelicraft.advancement.PSCriteria;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PSCriteria.class)
abstract class ServingMixin {
    @Inject(method = "drankBrew", at = @At("RETURN"), remap = false)
    private static void auram$served(Player actor, FluidStack drink, CallbackInfo ci) {
        DrugsProgress.served(actor, drink);
    }
}
