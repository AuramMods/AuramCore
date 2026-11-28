package art.arcane.auram.mixin.weather;

import art.arcane.auram.weather.OverworldWeather;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(DebugScreenOverlay.class)
abstract class WeatherDebugMixin {
    @Inject(method = "getGameInformation", at = @At("RETURN"))
    private void auram$weatherStatus(CallbackInfoReturnable<List<String>> callback) {
        Minecraft client = Minecraft.getInstance();
        if (client.level != null && client.level.dimension() == Level.OVERWORLD) {
            String line = OverworldWeather.debugLine(client.getSingleplayerServer());
            if (line != null) {
                callback.getReturnValue().add(line);
            }
        }
    }
}
