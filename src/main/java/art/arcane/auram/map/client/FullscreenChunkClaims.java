package art.arcane.auram.map.client;

import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.net.RequestChunkChangePacket;
import dev.ftb.mods.ftbchunks.net.RequestChunkChangePacket.ChunkChangeOp;
import dev.ftb.mods.ftbchunks.net.SendChunkPacket;
import dev.ftb.mods.ftblibrary.math.XZ;
import dev.ftb.mods.ftblibrary.ui.ScreenWrapper;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class FullscreenChunkClaims {
    private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<Claim>> CLAIMS = new HashMap<>();
    private static final String TEXT = "gui.auram.map.claims.";
    private static final Component MODE = Component.translatable(TEXT + "mode");
    private static final Component EDIT = Component.translatable(TEXT + "edit");
    private static final Component READ_ONLY = Component.translatable(TEXT + "read_only");
    private static final Component EXIT = Component.translatable(TEXT + "exit");
    private static final Component EXIT_READ_ONLY = Component.translatable(TEXT + "exit_read_only");
    private static final Component SYNCING = Component.translatable(TEXT + "syncing");
    private static final int STATUS_HEIGHT = 62;
    private static final int STATUS_MARGIN = 6;
    private static final double DRAG_DISTANCE_SQUARED = 9;
    private static Component limits = SYNCING;

    private boolean active;
    private Gesture click;
    private Component feedback;
    private long feedbackUntil;

    public interface Access {
        FullscreenChunkClaims auram$chunkClaims();

        void auram$toggleChunkClaims();

        boolean auram$exitChunkClaims();

        void auram$drawClaimTiles(GuiGraphics graphics);
    }

    public static Access onScreen(Screen screen) {
        return screen instanceof ScreenWrapper wrapper && wrapper.getGui() instanceof LargeMapScreen map
                ? (Access) map : null;
    }

    public static void resetServerData() {
        CLAIMS.clear();
        limits = SYNCING;
    }

    public static void syncLimits() {
        var counters = FTBChunksClient.INSTANCE.getChunkSummary();
        limits = Component.translatable(TEXT + "counts", counters.get(1), counters.get(3));
    }

    public static void syncClaims(ResourceKey<Level> dimension, UUID team, Collection<SendChunkPacket.SingleChunk> updates) {
        if (Util.NIL_UUID.equals(team)) {
            var claims = CLAIMS.get(dimension);
            if (claims == null) return;
            for (var update : updates) claims.remove(ChunkPos.asLong(update.getX(), update.getZ()));
            if (claims.isEmpty()) CLAIMS.remove(dimension);
            return;
        }
        var claims = CLAIMS.computeIfAbsent(dimension, ignored -> new Long2ObjectOpenHashMap<>());
        for (var update : updates) {
            boolean forced = update.getDateInfo(true, 0).forceLoaded() != null;
            claims.put(ChunkPos.asLong(update.getX(), update.getZ()), new Claim(team, forced));
        }
    }

    public boolean active() {
        return active;
    }

    public void setActive(boolean value) {
        active = value;
        click = null;
        feedback = null;
    }

    public void startClick(ResourceKey<Level> dimension, ChunkPos chunk, double x, double y, int button, boolean shift) {
        click = new Gesture(dimension, chunk, x, y, button, shift);
    }

    public boolean stillClicking(int button, double x, double y) {
        if (click == null || click.button != button) return false;
        double dx = x - click.x;
        double dy = y - click.y;
        if (dx * dx + dy * dy < DRAG_DISTANCE_SQUARED) return true;
        click = null;
        return false;
    }

    public void release(ResourceKey<Level> dimension, ChunkPos chunk, double x, double y, int button, boolean left) {
        if (!stillClicking(button, x, y)) return;
        var gesture = click;
        click = null;
        if (!active || chunk == null || !gesture.dimension.equals(dimension) || !gesture.chunk.equals(chunk)
                || !canEdit(dimension)) return;
        var claims = CLAIMS.get(dimension);
        var claim = claims == null ? null : claims.get(chunk.toLong());
        var operation = gesture.shift
                ? (claim != null && claim.forced ? ChunkChangeOp.UNLOAD : ChunkChangeOp.LOAD)
                : (left ? ChunkChangeOp.CLAIM : ChunkChangeOp.UNCLAIM);
        new RequestChunkChangePacket(operation, Set.of(XZ.of(chunk.x, chunk.z))).sendToServer();
    }

    public void showResult(int total, int changed, Set<ClaimResult.StandardProblem> problems) {
        if (!active) return;
        feedback = problems.isEmpty()
                ? Component.translatable("ftbchunks.claim_result", changed, total)
                        .withStyle(changed > 0 ? ChatFormatting.GREEN : ChatFormatting.RED)
                : problems.iterator().next().getMessage().copy().withStyle(ChatFormatting.RED);
        feedbackUntil = System.nanoTime() + 3_000_000_000L;
    }

    public void drawChunks(GuiGraphics graphics, ResourceKey<Level> dimension, FullscreenMapTransform view,
                           int width, int height, int top, ChunkPos hovered) {
        var claims = CLAIMS.get(dimension);
        if (claims != null) {
            var ownTeam = FTBTeamsAPI.api().getClientManager().selfTeam();
            UUID ownId = ownTeam == null ? null : ownTeam.getTeamId();
            var entries = claims.long2ObjectEntrySet().fastIterator();
            while (entries.hasNext()) {
                var entry = entries.next();
                long packed = entry.getLongKey();
                int x = ChunkPos.getX(packed);
                int z = ChunkPos.getZ(packed);
                if (hovered != null && hovered.x == x && hovered.z == z) continue;
                var value = entry.getValue();
                drawTile(graphics, view, x, z, width, height, top, value, ownId, false);
            }
            if (hovered != null) {
                drawTile(graphics, view, hovered.x, hovered.z, width, height, top,
                        claims.get(hovered.toLong()), ownId, true);
            }
        } else if (hovered != null) {
            drawTile(graphics, view, hovered.x, hovered.z, width, height, top, null, null, true);
        }
    }

    private static void drawTile(GuiGraphics graphics, FullscreenMapTransform view, int x, int z,
                                 int width, int height, int top, Claim claim, UUID ownId, boolean hovered) {
        int left = view.chunkEdgeX(x);
        int right = view.chunkEdgeX(x + 1);
        int y = view.chunkEdgeY(z);
        int bottom = view.chunkEdgeY(z + 1);
        if (right <= 0 || left >= width || bottom <= top || y >= height || right <= left || bottom <= y) return;
        int tint = claim == null ? 0xbceff2 : claim.forced ? 0xffcc65
                : claim.team.equals(ownId) ? 0x6ddacb : 0xc5a8ef;
        graphics.fill(left, y, right, bottom, (hovered ? 0x75000000 : 0x36000000) | tint);
        int outline = (hovered ? 0xff000000 : 0xc0000000) | tint;
        graphics.renderOutline(left, y, right - left, bottom - y, outline);
    }

    public void drawStatus(GuiGraphics graphics, ResourceKey<Level> dimension, int width, int top) {
        var font = Minecraft.getInstance().font;
        int panelWidth = statusWidth(width);
        int x = (width - panelWidth) / 2;
        int y = top + STATUS_MARGIN;
        boolean editable = canEdit(dimension);
        graphics.fill(x, y, x + panelWidth, y + STATUS_HEIGHT, 0xe9121d27);
        graphics.renderOutline(x, y, panelWidth, STATUS_HEIGHT, 0xff497481);
        drawStatusLine(graphics, font, MODE, width / 2, y + 6, panelWidth, 0xffa4f0e1);
        drawStatusLine(graphics, font, limits, width / 2, y + 18, panelWidth, 0xffe1eced);
        drawStatusLine(graphics, font, editable ? EDIT : READ_ONLY, width / 2, y + 30, panelWidth, 0xffe1eced);
        drawStatusLine(graphics, font, editable ? EXIT : EXIT_READ_ONLY, width / 2, y + 42, panelWidth, 0xffe1eced);
        if (feedback != null && System.nanoTime() < feedbackUntil) {
            int feedbackY = y + STATUS_HEIGHT + 2;
            graphics.fill(x, feedbackY, x + panelWidth, feedbackY + 15, 0xe9121d27);
            drawStatusLine(graphics, font, feedback, width / 2, feedbackY + 3, panelWidth, 0xffe1eced);
        }
    }

    private static void drawStatusLine(GuiGraphics graphics, Font font, Component text, int x, int y,
                                       int width, int color) {
        var line = font.substrByWidth(text, width - 12);
        graphics.drawCenteredString(font, Language.getInstance().getVisualOrder(line), x, y, color);
    }

    public boolean overStatus(double x, double y, int width, int top) {
        int panelWidth = statusWidth(width);
        int left = (width - panelWidth) / 2;
        int height = STATUS_HEIGHT + (feedback != null && System.nanoTime() < feedbackUntil ? 17 : 0);
        return x >= left && x < left + panelWidth && y >= top + STATUS_MARGIN && y < top + STATUS_MARGIN + height;
    }

    private static int statusWidth(int width) {
        return Math.max(12, Math.min(284, width - 48));
    }

    private static boolean canEdit(ResourceKey<Level> dimension) {
        var client = Minecraft.getInstance();
        return client.level != null && client.level.dimension().equals(dimension);
    }

    private record Claim(UUID team, boolean forced) {}

    private record Gesture(ResourceKey<Level> dimension, ChunkPos chunk, double x, double y, int button, boolean shift) {}
}
