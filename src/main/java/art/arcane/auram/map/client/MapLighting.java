package art.arcane.auram.map.client;

import art.arcane.auram.Auram;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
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
            var center = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
            // The world light cache and map clock can disagree about daylight on the client.
            double skyReduction = NearbyMapLight.skyLightReduction(sunlight);
            float nearby = NearbyMapLight.sample(center, RANDOM, pos -> nearbyLight(world, pos, skyReduction));
            float brightness = Float.isFinite(nearby) ? nearby : sunlight;
            if (sampled) MINIMAP.retarget(now, brightness);
            else MINIMAP.reset(brightness);
            sampledAt = now;
            sampled = true;
        }
    }

    private static double nearbyLight(ClientLevel world, BlockPos pos, double skyReduction) {
        if (world.isOutsideBuildHeight(pos)
                || !world.hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()))
                || world.getBlockState(pos).getLightBlock(world, pos) == 15) return -1;
        return NearbyMapLight.effectiveLight(world.getBrightness(LightLayer.BLOCK, pos),
                world.getBrightness(LightLayer.SKY, pos), skyReduction);
    }

    public static float minimapBrightness() {
        return MINIMAP.value(System.nanoTime());
    }

    public static int fullscreenShade(ResourceKey<Level> dimension) {
        return level != null && dimension.equals(level.dimension())
                ? Math.round(255 * FULLSCREEN.value(System.nanoTime())) : 255;
    }
}
