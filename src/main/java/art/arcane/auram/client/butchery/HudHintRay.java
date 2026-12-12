package art.arcane.auram.client.butchery;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderGuiEvent;

public final class HudHintRay {
    public interface Owner {
        HudHintRay auram$hintRay();
    }

    private static final ThreadLocal<HudHintRay> ACTIVE = new ThreadLocal<>();
    private Level level;
    private Entity entity;
    private Vec3 from;
    private Vec3 to;
    private BlockHitResult hit;

    public static void render(RenderGuiEvent.Pre event, Operation<Void> handler) {
        HudHintRay previous = ACTIVE.get();
        ACTIVE.set(((Owner) event).auram$hintRay());
        try {
            handler.call(event);
        } finally {
            ACTIVE.set(previous);
        }
    }

    public static BlockHitResult clip(Level level, ClipContext context, Entity entity) {
        HudHintRay ray = ACTIVE.get();
        if (ray == null) return level.clip(context);

        Vec3 from = context.getFrom();
        Vec3 to = context.getTo();
        if (level == ray.level && entity == ray.entity && from.equals(ray.from) && to.equals(ray.to)) {
            return ray.hit;
        }
        BlockHitResult hit = level.clip(context);
        ray.level = level;
        ray.entity = entity;
        ray.from = from;
        ray.to = to;
        ray.hit = hit;
        return hit;
    }
}
