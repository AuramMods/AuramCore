package art.arcane.auram.mixin.weather;

import art.arcane.auram.weather.client.CloudRainSearch;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraftforge.event.TickEvent;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;

@Pseudo
@Mixin(targets = "twilightforest.client.CloudEvents", remap = false)
abstract class TwilightCloudScanMixin {
    @Shadow @Final private static List<Object> RENDER_HELPER;
    @Unique private static CloudRainSearch auram$search;
    @Unique private static MethodHandle auram$factory;
    @Unique private static int auram$distance;

    @Inject(method = "clientTick", at = @At("HEAD"))
    private static void auram$changeLevel(TickEvent.ClientTickEvent event, CallbackInfo ci) {
        if (auram$search != null && !auram$search.matches(Minecraft.getInstance().level)) auram$reset();
    }

    @ModifyExpressionValue(method = "clientTick", at = @At(value = "INVOKE", ordinal = 0,
            target = "Ltwilightforest/TFConfig;getClientCloudBlockPrecipitationDistance()I"))
    private static int auram$distance(int actual) {
        auram$distance = actual;
        if (actual <= 0) auram$reset();
        return actual;
    }

    @ModifyExpressionValue(method = "clientTick", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getGameTime()J"))
    private static long auram$discoverClouds(long time) {
        var client = Minecraft.getInstance();
        if (auram$search == null || !auram$search.matches(client.level))
            auram$search = new CloudRainSearch(client.level, RENDER_HELPER, TwilightCloudScanMixin::auram$helper);
        auram$search.tick(BlockPos.containing(client.gameRenderer.getMainCamera().getPosition()),
                Minecraft.useFancyGraphics() ? 10 : 5, auram$distance);
        // Only the original ten-tick discovery branch consumes this value.
        return 1L;
    }

    @Unique private static Object auram$helper(BlockPos pos, Biome.Precipitation type, float strength, int bottom) {
        try {
            if (auram$factory == null) {
                var lookup = MethodHandles.lookup();
                var helper = lookup.findClass("twilightforest.client.CloudEvents$PrecipitationRenderHelper");
                auram$factory = lookup.findConstructor(helper, MethodType.methodType(void.class,
                        BlockPos.class, Biome.Precipitation.class, float.class, int.class));
            }
            return auram$factory.invoke(pos, type, strength, bottom);
        } catch (Throwable error) {
            throw new IllegalStateException("Could not construct Twilight Forest cloud precipitation", error);
        }
    }

    @Unique private static void auram$reset() {
        if (auram$search != null) {
            auram$search = null;
            RENDER_HELPER.clear();
        }
    }
}
