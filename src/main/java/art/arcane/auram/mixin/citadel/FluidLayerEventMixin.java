package art.arcane.auram.mixin.citadel;

import net.minecraft.client.renderer.ItemBlockRenderTypes;
import org.spongepowered.asm.mixin.Mixin;

/** After Citadel's handler is merged, the mixin plugin skips its event when nothing listens for it. */
@Mixin(ItemBlockRenderTypes.class)
abstract class FluidLayerEventMixin {}
