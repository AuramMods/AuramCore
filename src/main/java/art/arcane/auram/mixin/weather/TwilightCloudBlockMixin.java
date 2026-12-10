package art.arcane.auram.mixin.weather;

import art.arcane.auram.weather.client.CloudRainSearch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "twilightforest.block.CloudBlock", remap = false)
abstract class TwilightCloudBlockMixin implements CloudRainSearch.Cloud {}
