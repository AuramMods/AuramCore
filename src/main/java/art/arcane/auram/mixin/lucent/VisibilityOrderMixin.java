package art.arcane.auram.mixin.lucent;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** The mixin plugin reorders Lucent's light source visibility test once this is applied. */
@Pseudo
@Mixin(targets = "com.legacy.lucent.core.dynamic_lighting.DynamicLightingEngine", remap = false)
abstract class VisibilityOrderMixin {}
