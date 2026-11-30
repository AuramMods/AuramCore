package art.arcane.auram.origin;

import art.arcane.auram.Auram;
import art.arcane.auram.books.BookLibraryNetwork;
import art.arcane.auram.compat.dimensions.DimensionJournalNetwork;
import art.arcane.auram.mixin.origin.ResetPlayerListAccess;
import art.arcane.auram.mixin.origin.ResetStatsAccess;
import art.arcane.auram.mixin.origin.ResetWorldStorageAccess;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class OriginReset {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PENDING = "auram:origin_reset_pending";
    public static final int HOLD_MILLIS = 2500;
    private static final long HOLD_NANOS = TimeUnit.MILLISECONDS.toNanos(HOLD_MILLIS);
    private static final long REQUEST_NANOS = TimeUnit.MINUTES.toNanos(2);
    private static final Map<ServerPlayer, Request> REQUESTS = new HashMap<>();
    private static final Map<UUID, Running> RUNNING = new HashMap<>();

    private record Request(UUID token, String requester, long expires, long started) {
        Request holding(long timestamp) { return new Request(token, requester, expires, timestamp); }
    }

    private record Running(UUID token, CommandSourceStack source, MinecraftServer server) {}

    @FunctionalInterface
    interface ResetStep {
        void run() throws Exception;
    }

    private OriginReset() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var playerArgument = Commands.argument("player", EntityArgument.player())
                .executes(ctx -> request(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), false))
                .then(Commands.literal("--force")
                        .executes(ctx -> request(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), true)));
        dispatcher.register(Commands.literal("origin").requires(OriginReset::mayReset)
                .then(Commands.literal("reset").then(playerArgument)));
    }

    private static boolean mayReset(CommandSourceStack source) {
        return source.hasPermission(2) && (source.getEntity() instanceof ServerPlayer || source.hasPermission(4));
    }

    public static boolean pending(ServerPlayer player) {
        return isPending(player.getPersistentData());
    }

    private static boolean isPending(CompoundTag forgeData) {
        return forgeData.getCompound(Player.PERSISTED_NBT_TAG).getBoolean(PENDING);
    }

    static void setPending(ServerPlayer player, boolean pending) {
        var forgeData = player.getPersistentData();
        var persisted = forgeData.getCompound(Player.PERSISTED_NBT_TAG);
        if (pending) persisted.putBoolean(PENDING, true);
        else persisted.remove(PENDING);
        forgeData.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static int request(CommandSourceStack source, ServerPlayer player, boolean force) throws CommandSyntaxException {
        if (player instanceof FakePlayer || !player.isAlive()) throw failure("command.auram.origin.reset.alive");
        if (!OriginNetwork.available(player.connection.connection)) throw failure("command.auram.origin.reset.client");
        if (player.server.getLevel(ZeroDimension.key()) == null) throw failure("command.auram.origin.reset.no_zero");
        if (RUNNING.containsKey(player.getUUID())) throw failure("command.auram.origin.reset.busy");
        UUID token = UUID.randomUUID();
        if (force) {
            Request prior = REQUESTS.remove(player);
            start(player, prior == null ? token : prior.token(), source);
        } else {
            if (!OriginResetNetwork.available(player.connection.connection)) throw failure("command.auram.origin.reset.client");
            String requester = source.getTextName();
            if (requester.length() > 256) requester = requester.substring(0, 256);
            REQUESTS.put(player, new Request(token, requester, System.nanoTime() + REQUEST_NANOS, 0));
            OriginResetNetwork.send(player, token, OriginResetNetwork.Status.OFFER, requester);
            source.sendSuccess(() -> Component.translatable("command.auram.origin.reset.requested", player.getDisplayName()), false);
        }
        return 1;
    }

    private static CommandSyntaxException failure(String key) {
        return new SimpleCommandExceptionType(Component.translatable(key)).create();
    }

    static void respond(ServerPlayer player, UUID token, OriginResetNetwork.Action action) {
        Request pending = REQUESTS.get(player);
        if (pending == null || !pending.token().equals(token)) return;
        long now = System.nanoTime();
        if (now - pending.expires() >= 0 || action == OriginResetNetwork.Action.DECLINE) {
            REQUESTS.remove(player);
            OriginResetNetwork.send(player, token, OriginResetNetwork.Status.CLOSED, "");
            return;
        }
        switch (action) {
            case BEGIN -> {
                REQUESTS.put(player, pending.holding(now));
                OriginResetNetwork.send(player, token, OriginResetNetwork.Status.HOLDING, "");
            }
            case RELEASE -> REQUESTS.put(player, pending.holding(0));
            case CONFIRM -> {
                if (pending.started() == 0 || now - pending.started() < HOLD_NANOS) return;
                REQUESTS.remove(player);
                if (player.isAlive()) start(player, token, null);
                else OriginResetNetwork.send(player, token, OriginResetNetwork.Status.CLOSED, "");
            }
            case DECLINE -> { }
        }
    }

    static void resume(ServerPlayer player) {
        if (!pending(player)) return;
        if (RUNNING.containsKey(player.getUUID())) {
            OriginNetwork.sync(player);
            return;
        }
        LOGGER.info("Returning {} to the origin selector after an interrupted reset", player.getStringUUID());
        openSelector(player, UUID.randomUUID(), false);
    }

    private static void start(ServerPlayer player, UUID token, CommandSourceStack source) {
        UUID id = player.getUUID();
        var server = player.server;
        Running run = new Running(token, source, server);
        if (RUNNING.putIfAbsent(id, run) != null) return;

        attempt(player, "closing the confirmation", () -> OriginResetNetwork.send(player, token, OriginResetNetwork.Status.CLOSED, ""));
        if (!attempt(player, "entering Zero", () -> enterZero(player))) {
            RUNNING.remove(id, run);
            report(source, player, openSelector(player, token, false), false);
            return;
        }

        attempt(player, "syncing the pending reset", () -> OriginNetwork.sync(player));
        attempt(player, "saving the pending reset", () -> savePlayer(player));
        boolean wiped = attempt(player, "clearing vanilla data", () -> wipeVanilla(player));
        wiped &= OriginResetIntegrations.wipe(player);
        wiped &= attempt(player, "calling reset integrations", () -> MinecraftForge.EVENT_BUS.post(new OriginPlayerResetEvent(player)));
        attempt(player, "saving cleared player data", () -> savePlayer(player));
        boolean localWipeSucceeded = wiped;
        try {
            OriginResetIntegrations.wipeAdapt(player).whenComplete((ignored, error) ->
                    server.execute(() -> complete(player, run, localWipeSucceeded, error)));
        } catch (Exception | LinkageError error) {
            complete(player, run, localWipeSucceeded, error);
        }
    }

    private static void enterZero(ServerPlayer player) {
        var zero = player.server.getLevel(ZeroDimension.key());
        if (zero == null) throw new IllegalStateException("Zero is unavailable");
        setPending(player, true);
        if (player.level() != zero) {
            player.teleportTo(zero, ZeroDimension.START.x, ZeroDimension.START.y, ZeroDimension.START.z,
                    ZeroDimension.START_YAW, ZeroDimension.START_PITCH);
        }
        if (player.level() != zero) throw new IllegalStateException("The transfer to Zero was denied");
        OriginStart.freezeForReset(player);
    }

    private static void complete(ServerPlayer player, Running run, boolean wiped, Throwable error) {
        UUID id = player.getUUID();
        if (!RUNNING.remove(id, run)) return;
        if (error != null) logFailure(player, "clearing Adapt data", error);
        var live = player.server.getPlayerList().getPlayer(id);
        if (live == null || live.hasDisconnected()) return;
        boolean complete = wiped && error == null && live == player;
        // Clear the archive last, while discovery-based book grants are still suspended.
        complete &= attempt(live, "clearing the book library", () -> BookLibraryNetwork.reset(live));
        boolean opened = openSelector(live, run.token(), complete);
        report(run.source(), live, opened, complete);
    }

    private static boolean openSelector(ServerPlayer player, UUID token, boolean wiped) {
        if (!ZeroDimension.contains(player.level())) attempt(player, "returning to Zero", () -> enterZero(player));
        if (!ZeroDimension.contains(player.level())) {
            setPending(player, false);
            OriginResetNetwork.send(player, token, OriginResetNetwork.Status.CLOSED, "");
            player.sendSystemMessage(Component.translatable("command.auram.origin.reset.failed"));
            return false;
        }
        OriginStart.finishReset(player);
        boolean saved = attempt(player, "saving origin selection", () -> savePlayer(player));
        if (wiped && saved) attempt(player, "removing the old player backup", () -> removeOldPlayerBackup(player));
        attempt(player, "syncing dimension progress", () -> DimensionJournalNetwork.sync(player));
        OriginResetNetwork.send(player, token, OriginResetNetwork.Status.COMPLETED, "");
        OriginNetwork.sync(player);
        return true;
    }

    private static void report(CommandSourceStack source, ServerPlayer player, boolean opened, boolean wiped) {
        if (source == null) return;
        if (!opened) source.sendFailure(Component.translatable("command.auram.origin.reset.failed"));
        else source.sendSuccess(() -> Component.translatable(wiped ? "command.auram.origin.reset.finished"
                : "command.auram.origin.reset.partial", player.getDisplayName()), true);
    }

    static boolean attempt(ServerPlayer player, String stage, ResetStep step) {
        try {
            step.run();
            return true;
        } catch (Exception | LinkageError error) {
            logFailure(player, stage, error);
            return false;
        }
    }

    private static void logFailure(ServerPlayer player, String stage, Throwable error) {
        if (error instanceof CompletionException && error.getCause() != null) error = error.getCause();
        LOGGER.error("Origin reset failed while {} for {}", stage, player.getStringUUID(), error);
    }

    private static void wipeVanilla(ServerPlayer player) {
        // A fresh attached player provides the actual defaults for vanilla and Forge capabilities.
        // The constructor consults the live advancement tracker for this UUID, so restore its owner.
        var playerList = player.server.getPlayerList();
        CompoundTag clean;
        try {
            var defaults = new ServerPlayer(player.server, player.serverLevel(), player.getGameProfile());
            try {
                defaults.moveTo(ZeroDimension.START.x, ZeroDimension.START.y, ZeroDimension.START.z,
                        ZeroDimension.START_YAW, ZeroDimension.START_PITCH);
                clean = defaults.saveWithoutId(new CompoundTag());
            } finally {
                defaults.invalidateCaps();
            }
        } finally {
            playerList.getPlayerAdvancements(player);
        }
        player.getInventory().clearContent();
        player.getEnderChestInventory().clearContent();
        player.containerMenu.setCarried(ItemStack.EMPTY);
        player.closeContainer();
        var forgeData = new CompoundTag();
        var persisted = new CompoundTag();
        persisted.putBoolean(PENDING, true);
        forgeData.put(Player.PERSISTED_NBT_TAG, persisted);
        clean.put("ForgeData", forgeData);
        player.removeAllEffects();
        player.load(clean);
        player.getTags().clear();
        player.setRespawnPosition(net.minecraft.world.level.Level.OVERWORLD, null, 0, false, false);
        GameType.SPECTATOR.updatePlayerAbilities(player.getAbilities());
        player.onUpdateAbilities();
        player.connection.teleport(ZeroDimension.START.x, ZeroDimension.START.y, ZeroDimension.START.z,
                ZeroDimension.START_YAW, ZeroDimension.START_PITCH);
        player.inventoryMenu.broadcastFullState();
        player.connection.send(new ClientboundSetExperiencePacket(0, 0, 0));
        player.connection.send(new ClientboundSetHealthPacket(player.getHealth(), player.getFoodData().getFoodLevel(),
                player.getFoodData().getSaturationLevel()));
        player.getRecipeBook().removeRecipes(player.server.getRecipeManager().getRecipes(), player);
        player.getRecipeBook().sendInitialRecipeBook(player);

        var advancements = player.getAdvancements();
        for (var advancement : player.server.getAdvancements().getAllAdvancements()) {
            var criteria = new ArrayList<String>();
            advancements.getOrStartProgress(advancement).getCompletedCriteria().forEach(criteria::add);
            criteria.forEach(criterion -> advancements.revoke(advancement, criterion));
        }
        advancements.flushDirty(player);
        advancements.save();

        var stats = player.getStats();
        var values = ((ResetStatsAccess) stats).auram$statValues();
        for (var stat : new ArrayList<>(values.keySet())) stats.setValue(player, stat, 0);
        stats.sendStats(player);
        values.clear();
        stats.save();
    }

    private static void savePlayer(ServerPlayer player) {
        var server = player.server;
        var list = server.getPlayerList();
        ((ResetPlayerListAccess) list).auram$saveResetPlayer(player);
        if (OriginStart.isLocalOwner(player)) {
            // The integrated owner is loaded from level.dat ahead of the UUID save.
            ((ResetWorldStorageAccess) server).auram$worldStorage()
                    .saveDataTag(server.registryAccess(), server.getWorldData(), player.saveWithoutId(new CompoundTag()));
        }
    }

    private static void removeOldPlayerBackup(ServerPlayer player) throws IOException {
        var dir = player.server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        var saved = NbtIo.readCompressed(dir.resolve(player.getStringUUID() + ".dat").toFile());
        var forgeData = saved.getCompound("ForgeData");
        var profile = OriginApi.profileFromForgeData(forgeData);
        if (saved.hasUUID("UUID") && player.getUUID().equals(saved.getUUID("UUID"))
                && ZeroDimension.ID.toString().equals(saved.getString("Dimension")) && !isPending(forgeData)
                && OriginStart.waitingForSelection(profile)) {
            Files.deleteIfExists(dir.resolve(player.getStringUUID() + ".dat_old"));
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) REQUESTS.remove(player);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        RUNNING.values().removeIf(run -> run.server() == event.getServer());
    }
}
