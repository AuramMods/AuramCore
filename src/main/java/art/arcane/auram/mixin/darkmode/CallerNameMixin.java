package art.arcane.auram.mixin.darkmode;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** The mixin plugin lets Dark Mode Everywhere's caller lookup return a pinned ForgeGui caller without walking. */
@Pseudo
@Mixin(targets = "com.buuz135.darkmodeeverywhere.ClassUtil", remap = false)
abstract class CallerNameMixin {}
