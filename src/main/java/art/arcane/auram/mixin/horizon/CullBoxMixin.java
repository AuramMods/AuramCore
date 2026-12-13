package art.arcane.auram.mixin.horizon;

import art.arcane.auram.client.horizon.KeptBounds;
import com.llamalad7.mixinextras.sugar.Local;
import fr.clixmods.livinghorizon.render.CullBox;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "fr.clixmods.livinghorizon.render.CullBox", remap = false)
abstract class CullBoxMixin {
    @Redirect(method = "of(Lnet/minecraft/world/entity/Entity;FLfr/clixmods/livinghorizon/render/CullBox$Kept;)Lnet/minecraft/world/phys/AABB;",
            at = @At(value = "NEW", target = "net/minecraft/world/phys/AABB"))
    private static AABB auram$reuseBounds(double x1, double y1, double z1, double x2, double y2, double z2,
                                          @Local(index = 3) CullBox.Kept kept) {
        // This is the resolved holder, including the weak-map entry when the caller supplied none.
        return ((KeptBounds) (Object) kept).auram$bounds(x1, y1, z1, x2, y2, z2);
    }
}
