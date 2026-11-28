package art.arcane.auram.compat.thaumcraft;

import com.leclowndu93150.thaumaturge.api.research.scan.ScanExaminedEvent;
import com.leclowndu93150.thaumaturge.content.entity.EntityFluxRift;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

final class RiftCartographer {
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
    private static final int[] RANGE = {0, 24, 32, 48};
    private static final Map<ServerPlayer, Bearing> BEARINGS = new WeakHashMap<>();

    private RiftCartographer() {}

    static void examined(ScanExaminedEvent event) {
        ServerPlayer player = event.player();
        if (player instanceof FakePlayer || !(event.target().creature() instanceof EntityFluxRift rift)
                || !rift.isAlive() || rift.level() != player.level() || !player.hasLineOfSight(rift)) return;
        int rank = ThaumcraftAdaptations.rank(player, ThaumcraftAdaptations.Ability.CARTOGRAPHER);
        if (rank > 0 && player.distanceToSqr(rift) <= RANGE[rank] * RANGE[rank]) {
            BEARINGS.put(player, new Bearing(player.level().dimension(), rift.getUUID(),
                    player.level().getGameTime() + 20L * (5 + rank * 15)));
        }
    }

    static Component inspect(ServerPlayer player, int rank) {
        var marker = BEARINGS.get(player);
        var level = player.serverLevel();
        if (marker == null) return null;
        if (marker.expires <= level.getGameTime() || !marker.dimension.equals(level.dimension())) {
            BEARINGS.remove(player);
            return null;
        }
        if (!(level.getEntity(marker.rift) instanceof EntityFluxRift rift) || !rift.isAlive()
                || !level.hasChunkAt(rift.blockPosition())) return null;
        double distance = player.distanceTo(rift);
        if (distance > RANGE[rank]) return null;
        var offset = rift.position().subtract(player.position());
        double direction = Math.toDegrees(Math.atan2(-offset.x, offset.z));
        int sector = Math.floorMod((int) Math.round(Mth.wrapDegrees(direction - player.getYRot()) / 45.0), 8);
        return Component.translatable("auram.thaumcraft.rift.bearing", ARROWS[sector], Math.round(distance));
    }

    private record Bearing(ResourceKey<Level> dimension, UUID rift, long expires) {}
}
