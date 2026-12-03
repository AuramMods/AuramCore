package art.arcane.auram.weather.client;

import art.arcane.auram.Auram;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class RainAudio {
    private static final ResourceLocation RAIN = new ResourceLocation("weather.rain");
    private static final ResourceLocation RAIN_ABOVE = new ResourceLocation("weather.rain.above");
    private static final double AURAM_BLISS_RAIN_TOP_OFFSET = 62.0;
    private static double ceiling = Double.POSITIVE_INFINITY;

    private RainAudio() {}

    public static void setCloudLayerHeight(String height) {
        ceiling = rainCeiling(height);
    }

    static double rainCeiling(String height) {
        if (height != null) {
            try {
                double base = Double.parseDouble(height);
                if (Double.isFinite(base)) return base + AURAM_BLISS_RAIN_TOP_OFFSET;
            } catch (NumberFormatException ignored) {
                return Double.POSITIVE_INFINITY;
            }
        }
        return Double.POSITIVE_INFINITY;
    }

    static boolean isRain(ResourceLocation sound) {
        return RAIN.equals(sound) || RAIN_ABOVE.equals(sound);
    }

    static boolean isAboveRain(double listenerHeight, double rainCeiling) {
        return listenerHeight >= rainCeiling;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlaySound(PlaySoundEvent event) {
        if (!Double.isFinite(ceiling) || !isRain(event.getOriginalSound().getLocation()) || !WeatherClient.hasWeather()) {
            return;
        }
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (camera.isInitialized() && isAboveRain(camera.getPosition().y, ceiling)) {
            event.setSound(null);
        }
    }
}
