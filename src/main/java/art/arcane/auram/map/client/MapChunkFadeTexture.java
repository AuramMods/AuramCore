package art.arcane.auram.map.client;

import art.arcane.auram.client.MinimapFeather;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;

/** One texel per chunk, storing its age at upload in two 8-bit channels. */
public final class MapChunkFadeTexture {
    private int texture = -1;
    private int side;
    private long uploaded;

    public void update(MapChunkFade fade, int span, long now) {
        if (!fade.animating(now)) return;
        if (span != side) clear();
        if (texture == -1) texture = FTBChunksClient.INSTANCE.generateTextureId(span, span);
        side = span;
        uploaded = now;
        try (var image = new NativeImage(span, span, false)) {
            for (int z = 0; z < span; z++) {
                for (int x = 0; x < span; x++) {
                    // Round down so the GPU never reaches full opacity before the coverage check.
                    int age = (int) (65535 * MapChunkFade.fraction(fade.age(x, z, now)));
                    image.setPixelRGBA(x, z, 0xFF000000 | age);
                }
            }
            RenderSystem.bindTextureForSetup(texture);
            image.upload(0, 0, 0, false);
        }
    }

    public boolean active(MapChunkFade fade, long now) {
        return texture != -1 && fade.animating(now);
    }

    public void draw(MapChunkFade fade, long now, Runnable draw) {
        if (!active(fade, now)) {
            draw.run();
            return;
        }
        int previous = RenderSystem.getShaderTexture(3);
        RenderSystem.setShaderTexture(3, texture);
        MinimapFeather.setChunkFadeTime(MapChunkFade.fraction(now - uploaded));
        try {
            draw.run();
        } finally {
            RenderSystem.setShaderTexture(3, previous);
        }
    }

    public void clear() {
        if (texture != -1) TextureUtil.releaseTextureId(texture);
        texture = -1;
        side = 0;
    }
}
