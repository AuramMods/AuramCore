package art.arcane.auram.mixin.weather;

import art.arcane.auram.client.performance.AmbientBlockScan;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "org.orecruncher.dsurround.lib.scanner.Cuboid", remap = false)
abstract class AmbientCuboidMixin implements AmbientBlockScan.BoundsView {}
