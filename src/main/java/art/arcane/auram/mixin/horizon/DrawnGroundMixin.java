package art.arcane.auram.mixin.horizon;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** The mixin plugin rewrites accesses to the private chunk store before applying this mixin. */
@Pseudo
@Mixin(targets = "fr.clixmods.livinghorizon.compat.DrawnGround", remap = false)
abstract class DrawnGroundMixin {}
