package art.arcane.auram.smoke;

import art.arcane.auram.origin.OriginApi;
import com.mojang.authlib.GameProfile;
import dev.ftb.mods.ftbessentials.util.TeleportPos;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

final class OriginLandingSmoke {
    private static final BlockPos LANDING = new BlockPos(8, 70, 8);
    private static final Vec3 ARRIVAL = Vec3.atBottomCenterOf(LANDING);

    private OriginLandingSmoke() {}

    static void run(MinecraftServer server) throws Exception {
        var level = server.overworld();
        level.setDefaultSpawnPos(LANDING, 0);
        // The roof leaves no surface landing in the normal spawn search.
        var roof = LANDING.atY(level.getMaxBuildHeight() - 1);
        for (var pos : BlockPos.betweenClosed(roof.offset(-16, 0, -16), roof.offset(16, 0, 16))) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        }
        for (var pos : BlockPos.betweenClosed(LANDING.offset(-3, -1, -3), LANDING.offset(3, -1, 3))) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        }
        level.setBlock(LANDING.above(), Blocks.STONE.defaultBlockState(), 2);

        verify(server, level, OriginApi.KITCHEN_SINK);
        verify(server, level, OriginApi.ARISTOCRAT);

        for (var pos : BlockPos.betweenClosed(LANDING.offset(-3, -2, -3), LANDING.offset(3, 2, 3))) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        }
        var trapped = protectedPlayer(server, level, OriginApi.KITCHEN_SINK);
        trapped.hurt(trapped.damageSources().inWall(), trapped.getMaxHealth());
        check(trapped.isDeadOrDying() && trapped.correction == null,
                "an enclosed player can respawn when there is no safe escape");
        Files.writeString(Path.of("auram-origin-landing-pass.txt"), "PASS origin landings, look and movement, and return to obstruction\n");
        trapped.close();
        server.halt(false);
    }

    private static ProbePlayer protectedPlayer(MinecraftServer server, ServerLevel level, ResourceLocation origin) {
        var player = new ProbePlayer(server, level, origin);
        ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, player, 0, "f_8921_");
        player.moveTo(ARRIVAL.x, ARRIVAL.y, ARRIVAL.z, 0, 0);
        var profile = new CompoundTag();
        profile.putString("Id", origin.toString());
        profile.putLong("Home", LANDING.asLong());
        profile.putLong("SpawnProtectionUntil", System.currentTimeMillis() + 600_000);
        var persisted = new CompoundTag();
        persisted.put("auram:origin", profile);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        level.addNewPlayer(player);
        return player;
    }

    private static void verify(MinecraftServer server, ServerLevel level, ResourceLocation origin) {
        var player = protectedPlayer(server, level, origin);
        check(player.isInWall(), "blocked arrival intersects the roof");
        player.hurt(player.damageSources().inWall(), 1f);
        var correction = player.correction;
        if (player.isInWall() && correction != null) {
            player.hurt(player.damageSources().inWall(), 1f);
            System.out.printf("AURAM_ORIGIN_LOCK %s stayed at %s and changed correction %d to %d%n",
                    origin, player.position(), correction.getId(), player.correction.getId());
        }
        check(!player.isInWall(), origin + " escaped the obstructed arrival");
        check(player.getHealth() == player.getMaxHealth(), origin + " retained spawn protection");
        player.acknowledge();
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(70, 20, true));
        check(player.getYRot() == 70 && player.getXRot() == 20, origin + " can look after the rescue");

        player.connection.teleport(ARRIVAL.x + 100, ARRIVAL.y, ARRIVAL.z, 0, 0);
        player.acknowledge();
        var result = new TeleportPos(level.dimension(), LANDING).teleport(player);
        check(result == TeleportPos.TeleportResult.SUCCESS, origin + " can return with FTB Essentials");
        player.acknowledge();
        player.hurt(player.damageSources().inWall(), 1f);
        check(!player.isInWall(), origin + " can escape the same block after returning");
        player.acknowledge();
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(95, 10, true));
        check(player.getYRot() == 95 && player.getXRot() == 10, origin + " can turn after returning");
        var before = player.position();
        var away = before.subtract(ARRIVAL).multiply(1, 0, 1).normalize().scale(0.25);
        var destination = before.add(away);
        player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(
                destination.x, destination.y, destination.z, true));
        check(player.position().distanceToSqr(destination) < 0.0001 && !player.position().equals(before),
                origin + " can walk after returning");
        player.kill();
        check(player.isDeadOrDying(), origin + " can be killed by an operator during spawn protection");
        player.close();
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    private static final class ProbePlayer extends ServerPlayer {
        private final EmbeddedChannel channel;
        private ClientboundPlayerPositionPacket correction;

        private ProbePlayer(MinecraftServer server, ServerLevel level, ResourceLocation origin) {
            super(server, level, new GameProfile(UUID.randomUUID(), origin.getPath()));
            var transport = new Connection(PacketFlow.SERVERBOUND);
            channel = new EmbeddedChannel(transport);
            connection = new ServerGamePacketListenerImpl(server, transport, this) {
                @Override
                public void send(Packet<?> packet) {
                    if (packet instanceof ClientboundPlayerPositionPacket position) correction = position;
                }
            };
        }

        private void close() {
            serverLevel().removePlayerImmediately(this, Entity.RemovalReason.DISCARDED);
            channel.finishAndReleaseAll();
        }

        private void acknowledge() {
            check(correction != null, "server sent a position correction");
            var packet = correction;
            correction = null;
            connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(packet.getId()));
        }
    }
}
