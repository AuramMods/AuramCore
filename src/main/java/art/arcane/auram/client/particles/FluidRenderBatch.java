package art.arcane.auram.client.particles;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.lopymine.itp.utils.iac.RenderedFluidImage;
import net.minecraft.world.item.BucketItem;

import java.util.ArrayList;
import java.util.IdentityHashMap;

public final class FluidRenderBatch {
    private FluidRenderBatch() {}

    // Render-thread owned. No sprite or tint extension survives the current drain.
    private static boolean draining;
    private static IdentityHashMap<BucketItem, RenderedFluidImage> images;

    public static void drain(Operation<Void> tasks) {
        boolean outer = draining;
        draining = true;
        try {
            tasks.call();
        } finally {
            if (!outer) {
                images = null;
                draining = false;
            }
        }
    }

    public static RenderedFluidImage image(BucketItem bucket, Operation<RenderedFluidImage> render) {
        if (!draining) return render.call(bucket);
        if (images == null) images = new IdentityHashMap<>();
        if (!images.containsKey(bucket)) images.put(bucket, render.call(bucket));
        RenderedFluidImage source = images.get(bucket);
        return source == null ? null : new RenderedFluidImage(new ArrayList<>(source.getColors()), source.getColorGetter());
    }
}
