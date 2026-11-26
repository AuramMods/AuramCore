package art.arcane.auram.smoke;

import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Observe actual vanilla landing packets and exercise new terrain and dimension entry on private saves. */
@Mod.EventBusSubscriber(modid = "auram_patch_smoke")
public final class VoxyLandingSmoke {
    public static final boolean ENABLED = Boolean.getBoolean("auram.smoke.voxyLanding");
    private static final boolean ROUTE = Boolean.getBoolean("auram.smoke.voxyRoute");
    private static final Map<UUID, Probe> players = new HashMap<>();

    private VoxyLandingSmoke() {}

    public static void position(ServerPlayer player, double x, double z) {
        int chunkX = SectionPos.posToSectionCoord(x);
        int chunkZ = SectionPos.posToSectionCoord(z);
        var probe = players.computeIfAbsent(player.getUUID(), key -> new Probe());
        var dimension = player.serverLevel().dimension();
        if (probe.landing != null && chunkX == probe.landing.x && chunkZ == probe.landing.z
                && dimension == probe.landing.dimension) return;
        probe.landing = new Landing(dimension, chunkX, chunkZ);
        probe.arrivalTick = player.serverLevel().getServer().getTickCount();
        probe.mask = 0x1ff;
        System.out.println("AURAM_VOXY_BENCH request player=" + player.getGameProfile().getName()
                + " dimension=" + dimension.location() + " x=" + chunkX + " z=" + chunkZ
                + " epoch_ms=" + System.currentTimeMillis());
    }

    public static void sent(ServerPlayer player, int chunkX, int chunkZ) {
        var probe = players.get(player.getUUID());
        if (probe == null || probe.mask == 0) return;
        int x = chunkX - probe.landing.x + 1;
        int z = chunkZ - probe.landing.z + 1;
        if (x < 0 || x >= 3 || z < 0 || z >= 3 || player.serverLevel().dimension() != probe.landing.dimension) return;
        probe.mask &= ~(1 << (x + z * 3));
        if (probe.mask == 0) {
            System.out.println("AURAM_VOXY_BENCH delivered player=" + player.getGameProfile().getName()
                    + " dimension=" + probe.landing.dimension.location() + " x=" + probe.landing.x
                    + " z=" + probe.landing.z + " ticks=" + (player.serverLevel().getServer().getTickCount() - probe.arrivalTick)
                    + " epoch_ms=" + System.currentTimeMillis());
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (!ENABLED || event.phase != TickEvent.Phase.END) return;
        var server = event.getServer();
        var online = server.getPlayerList();
        players.keySet().removeIf(id -> online.getPlayer(id) == null);
        if (!ROUTE) return;
        for (var player : online.getPlayers()) {
            var probe = players.get(player.getUUID());
            if (probe == null || probe.mask != 0 || server.getTickCount() - probe.arrivalTick < 100) continue;
            if (probe.stage == 0) {
                probe.stage++;
                player.setGameMode(GameType.CREATIVE);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                player.teleportTo(4096.5, 200, -4095.5);
            } else if (probe.stage == 1) {
                var nether = server.getLevel(Level.NETHER);
                if (nether != null) {
                    probe.stage++;
                    player.teleportTo(nether, 4096.5, 100, -4095.5, 0, 0);
                }
            }
        }
    }

    private record Landing(net.minecraft.resources.ResourceKey<Level> dimension, int x, int z) {}

    private static final class Probe {
        private Landing landing;
        private int arrivalTick;
        private int mask;
        private int stage;
    }
}
