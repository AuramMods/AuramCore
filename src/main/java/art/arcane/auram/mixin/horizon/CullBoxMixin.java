package art.arcane.auram.mixin.horizon;

import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "fr.clixmods.livinghorizon.render.CullBox", remap = false)
abstract class CullBoxMixin {
    @Unique private static AABB auram$lastBox;

    // The view and occlusion passes request the same resolved bounds in succession.
    // Only the immutable value is shared. CullBox still validates its holder and the entity position.
    @Redirect(method = "of(Lnet/minecraft/world/entity/Entity;FLfr/clixmods/livinghorizon/render/CullBox$Kept;)Lnet/minecraft/world/phys/AABB;",
            at = @At(value = "NEW", target = "net/minecraft/world/phys/AABB"))
    private static AABB auram$reuseBounds(double x1, double y1, double z1, double x2, double y2, double z2) {
        AABB last = auram$lastBox;
        if (last != null && last.minX == x1 && last.minY == y1 && last.minZ == z1
                && last.maxX == x2 && last.maxY == y2 && last.maxZ == z2) return last;
        return auram$lastBox = new AABB(x1, y1, z1, x2, y2, z2);
    }
}
