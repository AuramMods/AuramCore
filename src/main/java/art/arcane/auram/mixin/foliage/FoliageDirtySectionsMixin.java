package art.arcane.auram.mixin.foliage;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Pseudo
@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer", remap = false)
abstract class FoliageDirtySectionsMixin {
    @Shadow @Final @Mutable private static Set<Long> DIRTY;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void auram$allowUpdatesDuringSectionScans(CallbackInfo callback) {
        Set<Long> sections = ConcurrentHashMap.newKeySet();
        sections.addAll(DIRTY);
        DIRTY = sections;
    }
}
