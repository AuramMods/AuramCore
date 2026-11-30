package art.arcane.auram.map.client;

import art.arcane.auram.Auram;
import art.arcane.auram.client.MinimapFeather;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** Retains the previous GPU terrain texture for the duration of one transition. */
@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class MapTerrainTransition {
    private static final long DURATION = TimeUnit.MILLISECONDS.toNanos(180);
    private static final Set<MapTerrainTransition> ACTIVE = new HashSet<>();
    private int previous = -1;
    private long started;
    private boolean fading;

    public void begin(int previous, long now) {
        clear();
        this.previous = previous;
        started = now;
        fading = true;
        ACTIVE.add(this);
    }

    public boolean active(long now) {
        return fading && now - started < DURATION;
    }

    static float progress(long elapsed) {
        float fraction = Math.max(0F, Math.min(1F, (float) elapsed / DURATION));
        return fraction * fraction * (3F - 2F * fraction);
    }

    public void draw(float offsetX, float offsetZ, float scale, Runnable draw) {
        long now = System.nanoTime();
        if (!active(now)) {
            draw.run();
            return;
        }
        int oldBinding = RenderSystem.getShaderTexture(2);
        MinimapFeather.setPreviousTerrain(offsetX, offsetZ, previous == -1 ? 0F : scale, progress(now - started));
        RenderSystem.setShaderTexture(2, previous == -1 ? 0 : previous);
        try {
            draw.run();
        } finally {
            RenderSystem.setShaderTexture(2, oldBinding);
        }
    }

    public void clear() {
        ACTIVE.remove(this);
        releasePrevious();
    }

    private void releasePrevious() {
        if (previous != -1) TextureUtil.releaseTextureId(previous);
        previous = -1;
        fading = false;
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        long now = System.nanoTime();
        ACTIVE.removeIf(transition -> {
            if (transition.active(now)) return false;
            transition.releasePrevious();
            return true;
        });
    }
}
