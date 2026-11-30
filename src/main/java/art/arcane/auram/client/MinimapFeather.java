package art.arcane.auram.client;

import art.arcane.auram.Auram;
import art.arcane.auram.weather.WeatherNetwork;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class MinimapFeather {
    private static ShaderInstance shader;

    private MinimapFeather() {}

    @SubscribeEvent
    public static void registerShader(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                new ResourceLocation(Auram.MODID, "minimap_feather"), DefaultVertexFormat.POSITION_COLOR_TEX),
                loaded -> shader = loaded);
    }

    public static boolean isLoaded() {
        return shader != null;
    }

    public static void use(float centerU, float centerV, float uvRadius, boolean circular, float terrainBrightness) {
        shader.safeGetUniform("TerrainBrightness").set(terrainBrightness);
        shader.safeGetUniform("MinimapBounds").set(centerU, centerV, uvRadius);
        shader.safeGetUniform("CircularMinimap").set(circular ? 1 : 0);
        shader.safeGetUniform("RadarBounds").set(0f, 0f, 0f);
        setPreviousTerrain(0F, 0F, 0F, 1F);
        setChunkFadeTime(-1F);
        setOverviewFadeTime(-1F);
        RenderSystem.setShader(() -> shader);
    }

    public static void setPreviousTerrain(float offsetX, float offsetZ, float scale, float progress) {
        shader.safeGetUniform("PreviousTerrain").set(offsetX, offsetZ, scale, progress);
    }

    public static void setChunkFadeTime(float time) {
        shader.safeGetUniform("ChunkFadeTime").set(time);
    }

    public static void setOverviewFadeTime(float time) {
        shader.safeGetUniform("OverviewFadeTime").set(time);
    }

    public static void setRadarBounds(WeatherNetwork.Window snapshot, double blockX, double blockZ, float zoom) {
        int side = snapshot.radius() * 2 + 1;
        float centerU = (float) ((blockX / 16.0 - (snapshot.x() - snapshot.radius())) / side);
        float centerV = (float) ((blockZ / 16.0 - (snapshot.z() - snapshot.radius())) / side);
        // FTB shows seven chunks of radius at zoom 1, around its interpolated player position.
        shader.safeGetUniform("RadarBounds").set(centerU, centerV, 7f / (zoom * side));
    }
}
