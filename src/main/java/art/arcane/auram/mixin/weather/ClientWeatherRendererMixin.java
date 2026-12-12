package art.arcane.auram.mixin.weather;

import art.arcane.auram.compat.nomadictents.TentDimensions;
import art.arcane.auram.weather.client.WeatherClient;
import art.arcane.auram.weather.client.WeatherTexture;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import static org.lwjgl.opengl.GL15C.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class ClientWeatherRendererMixin {
    @Shadow private ClientLevel level;

    @Unique private int auram$query;
    @Unique private long auram$weatherStart;
    @Unique private String auram$weatherMode = "stock";
    @Unique private long auram$nextMode;
    @Unique private boolean auram$discard;
    @Unique private boolean auram$queryOpen;

    @Inject(method = "renderSnowAndRain", at = @At("HEAD"))
    private void auram$timeVanillaWeather(CallbackInfo ci) {
        auram$weatherStart = System.nanoTime();
        if (auram$weatherStart >= auram$nextMode) {
            auram$nextMode = auram$weatherStart + 500000000L;
            var file = java.nio.file.Path.of("bliss-vapor-input");
            try { auram$weatherMode = java.nio.file.Files.exists(file) ? java.nio.file.Files.readString(file).trim() : "stock"; }
            catch (java.io.IOException ex) { throw new RuntimeException(ex); }
        }
        auram$discard = false;
        auram$queryOpen = false;
    }

    @Inject(method = "renderSnowAndRain", at = @At("RETURN"))
    private void auram$reportWeather(CallbackInfo ci) {
        long ns = System.nanoTime() - auram$weatherStart;
        if (auram$queryOpen) {
            glEndQuery(GL_SAMPLES_PASSED);
            int samples=glGetQueryObjectui(auram$query,GL_QUERY_RESULT);
            System.out.println("QA_WEATHER_SAMPLES " + samples);
        }
        if (auram$discard) System.out.printf("QA_WEATHER_DRAW %s ns=%d%n",auram$weatherMode,ns);
    }

    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void auram$skipTentClouds(CallbackInfo callback) {
        if (TentDimensions.isTent(this.level)) callback.cancel();
    }

    @WrapOperation(method = "renderSnowAndRain", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
    private float auram$localPrecipitationVisual(ClientLevel level, float partialTick, Operation<Float> vanilla,
                                                LightTexture light, float tickFraction, double x, double y, double z) {
        auram$discard = WeatherTexture.discardsOverworldWeather();
        auram$queryOpen = auram$discard && auram$weatherMode.equals("proof") && glGetQueryi(GL_SAMPLES_PASSED,GL_CURRENT_QUERY)==0;
        if (auram$queryOpen) {
            if (auram$query == 0) auram$query = glGenQueries();
            glBeginQuery(GL_SAMPLES_PASSED,auram$query);
        }
        if (auram$discard && auram$weatherMode.equals("skip")) return 0.0f;
        return auram$samplePrecipitation(level, partialTick, vanilla, x, z);
    }

    @ModifyArg(method = "renderSnowAndRain", index = 0, require = 4, expect = 4,
            slice = @Slice(from = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;RAIN_LOCATION:Lnet/minecraft/resources/ResourceLocation;"),
                    to = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/LevelRenderer;SNOW_LOCATION:Lnet/minecraft/resources/ResourceLocation;")),
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;color(FFFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private float auram$markVanillaRain(float red) {
        // The shared particle shader restores the red channel and tints only rain, even in mixed biomes.
        return WeatherTexture.marksVanillaRain() ? 0.99f : red;
    }

    @WrapOperation(method = "tickRain", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getRainLevel(F)F"))
    private float auram$localRainSound(ClientLevel level, float partialTick, Operation<Float> vanilla, Camera camera) {
        var position = camera.getPosition();
        return auram$samplePrecipitation(level, partialTick, vanilla, position.x, position.z);
    }

    private static float auram$samplePrecipitation(ClientLevel level, float partialTick, Operation<Float> vanilla,
                                                   double x, double z) {
        float local = WeatherClient.vanillaPrecipitation(x, z);
        return local < 0 ? vanilla.call(level, partialTick) : local;
    }
}
