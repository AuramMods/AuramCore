package art.arcane.auram.weather.client;

import art.arcane.auram.Auram;
import art.arcane.auram.light.Light;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class FluxLight {
    private static final ResourceLocation SOURCE = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "flux_weather");
    private static final int COLOR = 0x7135bd;
    private static ClientLevel level;
    private static BlockPos anchor;
    private static long nextPick;

    private FluxLight() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var client = Minecraft.getInstance();
        if (client.level != level) {
            level = client.level;
            anchor = null;
            nextPick = 0;
        }
        if (level == null || client.player == null || client.isPaused()) return;
        long now = level.getGameTime();
        if (now < nextPick) return;
        nextPick = now + 5;
        if (anchor != null) {
            Light.stopEmitter(level, SOURCE, anchor);
            anchor = null;
        }

        var chunk = client.player.chunkPosition();
        float intensity = WeatherClient.hasWeather() ? WeatherClient.flux(chunk.x, chunk.z) : 0f;
        if (intensity < 0.75f) return;
        var origin = BlockPos.containing(client.player.getEyePosition());
        var random = level.random;
        for (int attempt = 0; attempt < 8; attempt++) {
            BlockPos candidate = origin.offset(random.nextInt(11) - 5, random.nextInt(7) - 3, random.nextInt(11) - 5);
            if (candidate.equals(origin) || level.isOutsideBuildHeight(candidate) || !level.hasChunkAt(candidate)
                    || level.getBlockState(candidate).isCollisionShapeFullBlock(level, candidate)) continue;
            if (Light.setEmitter(level, SOURCE, candidate, COLOR, intensity)) {
                anchor = candidate;
                return;
            }
        }
        if (Light.setEmitter(level, SOURCE, origin, COLOR, intensity)) anchor = origin;
    }
}
