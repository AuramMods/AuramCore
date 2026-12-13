package art.arcane.auram.mixin.horizon;

import art.arcane.auram.client.horizon.KeptBounds;
import fr.clixmods.livinghorizon.render.CullBox;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = CullBox.Kept.class, remap = false)
abstract class KeptBoundsMixin implements KeptBounds {
    @Unique private AABB auram$lastBox;

    @Override
    public AABB auram$bounds(double x1, double y1, double z1, double x2, double y2, double z2) {
        AABB last = auram$lastBox;
        if (last != null && last.minX == x1 && last.minY == y1 && last.minZ == z1
                && last.maxX == x2 && last.maxY == y2 && last.maxZ == z2) return last;
        return auram$lastBox = new AABB(x1, y1, z1, x2, y2, z2);
    }
}
