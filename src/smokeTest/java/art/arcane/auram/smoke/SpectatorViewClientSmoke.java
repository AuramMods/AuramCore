package art.arcane.auram.smoke;

import art.arcane.auram.origin.OriginApi;
import com.google.gson.GsonBuilder;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Clicks while spectating a mob in every camera view. Needs Shoulder Surfing. Writes a report before checking it. */
@Mod.EventBusSubscriber(modid = "auram_patch_smoke", value = Dist.CLIENT)
public final class SpectatorViewClientSmoke {
    private static final int SETTLE_TICKS = 12;
    private static final int STEP_TIMEOUT_TICKS = 600;
    private static final List<String> PACKETS = new CopyOnWriteArrayList<>();
    private static final Map<String, Object> REPORT = new LinkedHashMap<>();
    private static final List<String> FAULTS = new ArrayList<>();
    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static boolean started;
    private static int waited;
    private static int skeleton;
    private static int cow;

    private record Step(String name, BooleanSupplier ready, Runnable action) {}

    private SpectatorViewClientSmoke() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (!"spectator-view".equals(System.getProperty("auram.smoke")) || event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getInstance();
        try {
            if (!started) {
                if (client.getOverlay() != null || client.screen == null) return;
                started = true;
                open(client);
                return;
            }
            if (client.screen instanceof DisconnectedScreen) {
                REPORT.put("packets_before_disconnect", packets());
                FAULTS.add("the server disconnected the player");
                finish(client);
                return;
            }
            Step step = STEPS.peek();
            if (step == null) return;
            if (step.ready().getAsBoolean()) {
                waited = 0;
                STEPS.remove();
                step.action().run();
            } else if (++waited > STEP_TIMEOUT_TICKS) {
                FAULTS.add("timed out waiting for " + step.name() + ", camera on " + client.getCameraEntity());
                finish(client);
            }
        } catch (Throwable error) {
            error.printStackTrace();
            FAULTS.add(error.toString());
            finish(client);
        }
    }

    private static void open(Minecraft client) {
        var settings = new LevelSettings("Auram Spectator QA", GameType.CREATIVE, false,
                Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        client.createWorldOpenFlows().createFreshLevel("auram-spectator-smoke", settings, new WorldOptions(104729L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
        // The start dimension holds the camera until an origin is chosen.
        then("the start dimension", () -> client.level != null && client.player != null && client.getOverlay() == null,
                () -> onServer(client, SpectatorViewClientSmoke::leaveOrigin));
        then("the overworld", () -> client.level != null && client.level.dimension() == Level.OVERWORLD
                        && client.player != null && client.screen == null && client.level.hasChunkAt(client.player.blockPosition()),
                () -> {
                    probe(client);
                    onServer(client, player -> {
                        player.serverLevel().setDayTime(18000);
                        BlockPos at = player.blockPosition();
                        // The cow looks at the skeleton's back. Nothing stands in front of the skeleton.
                        cow = place(player, EntityType.COW, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                        skeleton = place(player, EntityType.SKELETON, at.getX() + 0.5, at.getY(), at.getZ() + 2.5);
                        player.setGameMode(GameType.SPECTATOR);
                    });
                });
        // The client ignores a camera switch to an entity it has not been sent yet.
        then("both mobs", () -> client.level.getEntity(skeleton) != null && client.level.getEntity(cow) != null, () -> {});
        watch(client, "cow");

        click(client, "first_person_attack", client.options.keyAttack, () ->
                expect(packets().contains("ATTACK skeleton"), "a first person click should still attack the skeleton in front"));
        then("the camera to switch to the skeleton", () -> watching(client, "skeleton"),
                () -> REPORT.put("first_person_click_switched_to_skeleton", true));

        settle(client, () -> KeyMapping.click(client.options.keyTogglePerspective.getKey()));
        clicks(client, "skeleton", "shoulder", CameraType.THIRD_PERSON_BACK, true);
        for (CameraType type : List.of(CameraType.THIRD_PERSON_FRONT, CameraType.THIRD_PERSON_BACK)) {
            settle(client, () -> client.options.setCameraType(type));
            clicks(client, "skeleton", type.name().toLowerCase(Locale.ROOT), type, false);
        }
        watch(client, "cow");
        settle(client, () -> KeyMapping.click(client.options.keyTogglePerspective.getKey()));
        clicks(client, "cow", "shoulder", CameraType.THIRD_PERSON_BACK, true);
        settle(client, () -> expect(REPORT.containsValue("own player"), "no crosshair landed on the own player"));

        settle(client, () -> KeyMapping.click(client.options.keyChat.getKey()));
        then("chat", () -> client.screen instanceof ChatScreen, () -> {
            REPORT.put("chat_opens", true);
            client.setScreen(null);
        });
        settle(client, () -> KeyMapping.set(client.options.keyShift.getKey(), true));
        then("sneaking to leave the cow", () -> client.getCameraEntity() == client.player, () -> {
            KeyMapping.set(client.options.keyShift.getKey(), false);
            REPORT.put("sneak_leaves", true);
        });
        // The general guard, without the spectator rule in front of it.
        settle(client, () -> {
            PACKETS.clear();
            client.gameMode.attack(client.player, client.player);
            client.gameMode.interact(client.player, client.player, InteractionHand.MAIN_HAND);
            client.gameMode.interactAt(client.player, client.player, new EntityHitResult(client.player), InteractionHand.MAIN_HAND);
        });
        settle(client, () -> {
            REPORT.put("direct_self_calls", packets());
            expect(packets().isEmpty(), "direct calls on the own player sent " + packets());
            finish(client);
        });
    }

    private static void leaveOrigin(ServerPlayer player) {
        try {
            var select = OriginApi.class.getDeclaredMethod("select", ServerPlayer.class, ResourceLocation.class);
            select.setAccessible(true);
            select.invoke(null, player, OriginApi.KITCHEN_SINK);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not choose an origin", error);
        }
        var level = player.server.overworld();
        var spawn = level.getSharedSpawnPos();
        player.teleportTo(level, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0, 0);
    }

    private static void watch(Minecraft client, String mob) {
        settle(client, () -> onServer(client, player -> player.setCamera(player.serverLevel().getEntity(mob.equals("cow") ? cow : skeleton))));
        then("the view of the " + mob, () -> watching(client, mob), () -> {});
    }

    private static boolean watching(Minecraft client, String mob) {
        return client.getCameraEntity() != null && describe(client, client.getCameraEntity().getId()).equals(mob);
    }

    private static void clicks(Minecraft client, String mob, String view, CameraType type, boolean overShoulder) {
        String name = mob + "_" + view;
        settle(client, () -> {
            expect(client.options.getCameraType() == type && shoulderSurfing().equals(overShoulder),
                    name + " is in " + client.options.getCameraType() + ", shoulder surfing " + shoulderSurfing());
            REPORT.put(name + "_body_below_eyes", client.getCameraEntity().getEyePosition().subtract(client.player.position()).toString());
        });
        click(client, name + "_attack", client.options.keyAttack, () -> expectQuiet(client, mob, name + " attack"));
        click(client, name + "_use", client.options.keyUse, () -> expectQuiet(client, mob, name + " use"));
        click(client, name + "_pick", client.options.keyPickItem, () -> expectQuiet(client, mob, name + " pick"));
    }

    private static Object shoulderSurfing() {
        try {
            Class<?> api = Class.forName("com.github.exopandora.shouldersurfing.api.client.IShoulderSurfing");
            return api.getMethod("isShoulderSurfing").invoke(api.getMethod("getInstance").invoke(null));
        } catch (ReflectiveOperationException error) {
            return error.toString();
        }
    }

    private static void click(Minecraft client, String name, KeyMapping key, Runnable check) {
        settle(client, () -> {
            var hit = client.hitResult;
            REPORT.put(name + "_crosshair", hit instanceof EntityHitResult entity ? describe(client, entity.getEntity().getId())
                    : hit == null ? "none" : hit.getType().name());
            PACKETS.clear();
            KeyMapping.click(key.getKey());
        });
        settle(client, () -> {
            REPORT.put(name + "_packets", packets());
            check.run();
        });
    }

    private static void expectQuiet(Minecraft client, String mob, String action) {
        expect(packets().isEmpty(), action + " sent " + packets());
        expect(watching(client, mob), action + " changed the camera");
    }

    private static int place(ServerPlayer player, EntityType<? extends Mob> type, double x, double y, double z) {
        Mob mob = type.create(player.serverLevel());
        mob.moveTo(x, y, z, 0, 0);
        mob.setYHeadRot(0);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        if (!player.serverLevel().addFreshEntity(mob)) throw new IllegalStateException("Could not add " + type);
        return mob.getId();
    }

    private static void probe(Minecraft client) {
        client.getConnection().getConnection().channel().pipeline().addBefore("packet_handler", "auram_spectator_probe",
                new ChannelOutboundHandlerAdapter() {
                    @Override
                    public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) throws Exception {
                        if (message instanceof ServerboundInteractPacket packet) {
                            var buffer = new FriendlyByteBuf(Unpooled.buffer());
                            packet.write(buffer);
                            int target = buffer.readVarInt();
                            PACKETS.add(List.of("INTERACT", "ATTACK", "INTERACT_AT").get(buffer.readVarInt()) + " " + describe(client, target));
                            buffer.release();
                        } else if (message instanceof ServerboundSwingPacket || message instanceof ServerboundUseItemPacket
                                || message instanceof ServerboundUseItemOnPacket || message instanceof ServerboundPlayerActionPacket) {
                            PACKETS.add(message.getClass().getSimpleName());
                        }
                        super.write(context, message, promise);
                    }
                });
    }

    private static String describe(Minecraft client, int id) {
        Entity own = client.player;
        return own != null && id == own.getId() ? "own player" : id == skeleton ? "skeleton" : id == cow ? "cow" : "entity " + id;
    }

    private static List<String> packets() {
        return List.copyOf(PACKETS);
    }

    private static void onServer(Minecraft client, Consumer<ServerPlayer> action) {
        var server = client.getSingleplayerServer();
        var id = client.player.getUUID();
        server.submit(() -> action.accept(server.getPlayerList().getPlayer(id))).join();
    }

    private static void then(String name, BooleanSupplier ready, Runnable action) {
        STEPS.add(new Step(name, ready, action));
    }

    private static void settle(Minecraft client, Runnable action) {
        int[] ticks = {0};
        then("a pause", () -> ++ticks[0] >= SETTLE_TICKS, action);
    }

    private static void expect(boolean condition, String fault) {
        if (!condition) FAULTS.add(fault);
    }

    private static void finish(Minecraft client) {
        STEPS.clear();
        REPORT.put("faults", FAULTS);
        try {
            Files.writeString(Path.of("auram-spectator-view.json"), new GsonBuilder().setPrettyPrinting().create().toJson(REPORT) + "\n");
            if (FAULTS.isEmpty()) Files.writeString(Path.of("auram-spectator-view-pass.txt"), "ok\n");
        } catch (Exception error) {
            error.printStackTrace();
        }
        client.stop();
    }
}
