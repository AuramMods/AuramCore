package art.arcane.auram.mixin.softimprints;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** The mixin plugin replaces fromQuad's varargs finite check with scalar checks before applying this mixin. */
@Pseudo
@Mixin(targets = "com.nine.softimprints.core.contact.model.snapshot.ModelContactSnapshotBox", remap = false)
abstract class SnapshotBoxFiniteMixin {}
