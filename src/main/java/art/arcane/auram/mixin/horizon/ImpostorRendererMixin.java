package art.arcane.auram.mixin.horizon;

import art.arcane.auram.client.horizon.ImpostorViewPick;
import fr.clixmods.livinghorizon.render.impostor.ImpostorRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ImpostorRenderer.class, remap = false)
abstract class ImpostorRendererMixin {
    @Redirect(method = {"quad", "octahedral"}, require = 2, at = @At(value = "INVOKE",
            target = "Lfr/clixmods/livinghorizon/render/impostor/ImpostorViews;pick(IDDDD[D)[I"))
    private static int[] auram$pickForDraw(int grid, double yaw, double dx, double dy, double dz, double[] ignored) {
        return ImpostorViewPick.current().pick(grid, yaw, dx, dy, dz);
    }
}
