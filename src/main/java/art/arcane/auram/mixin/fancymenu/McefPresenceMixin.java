package art.arcane.auram.mixin.fancymenu;

import net.minecraftforge.client.loading.ClientModLoader;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "de.keksuccino.fancymenu.util.mcef.MCEFUtil", remap = false)
public abstract class McefPresenceMixin {
    @Unique private static volatile Boolean auram$mcefPresent;

    // The target reaches this literal only after checking its volatile critical-failure flag.
    @Inject(method = "isMCEFLoaded", at = @At(value = "CONSTANT",
            args = "stringValue=com.cinemamod.mcef.MCEF"), cancellable = true)
    private static void auram$usePresence(CallbackInfoReturnable<Boolean> cir) {
        Boolean present = auram$mcefPresent;
        if (present != null) cir.setReturnValue(present);
    }

    // Returns 1 and 2 are the successful lookup and its exception handler.
    // Return 0 is a critical failure and must never be cached as class absence.
    @Inject(method = "isMCEFLoaded", at = {
            @At(value = "RETURN", ordinal = 1), @At(value = "RETURN", ordinal = 2)
    })
    private static void auram$rememberProbe(CallbackInfoReturnable<Boolean> cir) {
        if (ModList.get() != null && !ClientModLoader.isLoading()) {
            auram$mcefPresent = cir.getReturnValue();
        }
    }
}
