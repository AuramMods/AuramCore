package art.arcane.auram.mixin.darkmode;

import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;

/** After Veil's handler is merged, the mixin plugin marks the setShader supplier calls ForgeGui's bind reaches. */
@Mixin(value = RenderSystem.class, remap = false)
abstract class ShaderInvocationMixin {}
