package art.arcane.auram.mixin.weather;

import art.arcane.auram.weather.OverworldWeather;
import art.arcane.auram.weather.WeatherNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

// BetterF3 adds its panel at priority 1000. Voxy prepends its metrics to this list at 1100.
@Mixin(value = DebugScreenOverlay.class, priority = 1050)
abstract class WeatherDebugMixin {
    @Inject(method = "getSystemInformation", at = @At("RETURN"))
    private void auram$weatherStatus(CallbackInfoReturnable<List<String>> callback) {
        String line = auram$weatherLine();
        if (line != null) {
            callback.getReturnValue().add(0, line);
        }
    }

    @Dynamic("Right-hand system panel added by BetterF3")
    @Inject(method = "betterF3$newRightText", at = @At("RETURN"), remap = false, require = 0)
    private void auram$betterF3WeatherStatus(CallbackInfoReturnable<List<Component>> callback) {
        String line = auram$weatherLine();
        if (line != null) {
            callback.getReturnValue().add(0, Component.literal(line));
        }
    }

    @Unique
    private static String auram$weatherLine() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return null;
        var dimension = client.level.dimension();
        if (dimension.equals(WeatherNetwork.ATUM)) return OverworldWeather.debugLine(client.getSingleplayerServer(), true);
        return dimension == Level.OVERWORLD ? OverworldWeather.debugLine(client.getSingleplayerServer(), false) : null;
    }
}
