package art.arcane.auram.map.client;

import art.arcane.auram.Auram;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModList;

import java.util.Random;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class MapLighting {
    private static final long SAMPLE_INTERVAL = 1_000_000_000L;
    private static final MapLightAnimation MINIMAP = new MapLightAnimation();
    private static final MapLightAnimation FULLSCREEN = new MapLightAnimation();
    private static final MapDayClock CLOCK = new MapDayClock();
    private static final Random RANDOM = new Random();
    private static ClientLevel level;
    private static long sampledAt;
    private static boolean sampled;
    private static boolean hasNearbyLight;

    private MapLighting() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !ModList.get().isLoaded("ftbchunks")) return;
        var client = Minecraft.getInstance();
        var world = client.level;
        var player = client.player;
        boolean newWorld = level != world;
        if (newWorld) {
            level = world;
            CLOCK.reset();
            MINIMAP.reset(1);
            FULLSCREEN.reset(1);
            sampled = false;
            hasNearbyLight = false;
        }
        if (world == null || player == null || client.isPaused()) return;

        long now = System.nanoTime();
        var dimension = world.dimensionType();
        long day = CLOCK.tick(world.getGameTime(), world.getDayTime(),
                world.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT));
        // The Nether and other dimensions without skylight do not follow the sun.
        float sunlight = dimension.hasSkyLight() ? MapDayClock.brightness(dimension.timeOfDay(day)) : 1;
        if (newWorld) FULLSCREEN.reset(sunlight);
        else FULLSCREEN.retarget(now, sunlight);

        if (!sampled || now - sampledAt >= SAMPLE_INTERVAL) {
            sampledAt = now;
            sampled = true;
            var center = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
            float nearby = NearbyMapLight.sample(center, RANDOM, pos -> nearbyLight(world, pos));
            if (Float.isFinite(nearby)) {
                if (hasNearbyLight) MINIMAP.retarget(now, nearby);
                else MINIMAP.reset(nearby);
                hasNearbyLight = true;
            }
        }
    }

    private static int nearbyLight(ClientLevel world, BlockPos pos) {
        if (world.isOutsideBuildHeight(pos)
                || !world.hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()))
                || world.getBlockState(pos).getLightBlock(world, pos) == 15) return -1;
        // Combines emitted block light with skylight reduced by the current time and weather.
        return world.getMaxLocalRawBrightness(pos);
    }

    public static float minimapBrightness() {
        return MINIMAP.value(System.nanoTime());
    }

    public static int fullscreenShade(ResourceKey<Level> dimension) {
        return level != null && dimension.equals(level.dimension())
                ? Math.round(255 * FULLSCREEN.value(System.nanoTime())) : 255;
    }
}
