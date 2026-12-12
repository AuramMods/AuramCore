package art.arcane.auram.mixin.fwa;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "fr.madu59.fwa.Animations", remap = false)
abstract class SectionLookupMixin {
    @Unique private static final ThreadLocal<Long> auram$lastSection = new ThreadLocal<>();

    @Redirect(method = {"getAt", "containsAt"}, at = @At(value = "INVOKE",
            target = "Ljava/lang/Long;valueOf(J)Ljava/lang/Long;"), require = 2)
    private Long auram$reuseSectionKey(long key) {
        Long previous = auram$lastSection.get();
        if (previous != null && previous.longValue() == key) return previous;

        Long boxed = Long.valueOf(key);
        auram$lastSection.set(boxed);
        return boxed;
    }
}
