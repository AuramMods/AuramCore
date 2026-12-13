package art.arcane.auram.mixin.menu;

import art.arcane.auram.client.menu.AdaptBookLayer;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL14;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// Applying after Oculus inserts these HEAD stores ahead of its blend lock.
@Mixin(value = GlStateManager.class, priority = 900)
abstract class GuiLayerSeparateBlendMixin {
    @ModifyVariable(method = "_blendFuncSeparate", at = @At("HEAD"), argsOnly = true, index = 2)
    private static int auram$alphaSource(int alphaSource, int source, int destination) {
        return auram$captureCoverage(source, destination) ? GL14.GL_ONE : alphaSource;
    }

    @ModifyVariable(method = "_blendFuncSeparate", at = @At("HEAD"), argsOnly = true, index = 3)
    private static int auram$alphaDestination(int alphaDestination, int source, int destination) {
        return auram$captureCoverage(source, destination) ? GL14.GL_ONE_MINUS_SRC_ALPHA : alphaDestination;
    }

    @Unique
    private static boolean auram$captureCoverage(int source, int destination) {
        return AdaptBookLayer.capturing() && source == GL14.GL_SRC_ALPHA && destination == GL14.GL_ONE_MINUS_SRC_ALPHA;
    }
}
