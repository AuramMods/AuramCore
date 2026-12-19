package art.arcane.auram.mixin.darkmode;

import net.minecraftforge.client.gui.overlay.ForgeGui;
import org.spongepowered.asm.mixin.Mixin;

/** The mixin plugin marks ForgeGui's overlay shader bind for Dark Mode Everywhere's caller lookup. */
@Mixin(value = ForgeGui.class, remap = false)
abstract class OverlayWindowMixin {}
