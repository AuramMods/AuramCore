package art.arcane.auram.map.client;

import art.arcane.auram.Auram;
import art.arcane.auram.weather.WeatherCellEncoding;
import art.arcane.auram.weather.WeatherNetwork;
import art.arcane.auram.weather.client.WeatherClient;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.gui.RegionMapPanel;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.ui.Button;
import dev.ftb.mods.ftblibrary.ui.Theme;
import dev.ftb.mods.ftblibrary.ui.Widget;
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

public final class WeatherRadar extends Widget {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "weather_radar");
    private static final long REFRESH_NANOS = 2_000_000_000L;
    private static final int MAX_ALPHA = 127;
    private final LargeMapScreen map;
    private Layer layer;
    private DynamicTexture texture;
    private int[] cells;
    private WeatherNetwork.Window sampled;
    private long nextRefresh;
    private int minRegionX;
    private int minRegionZ;
    private float pixelsPerChunk;

    public enum Layer {
        HUMIDITY("H", "humidity", 0xff46d7bb),
        PRESSURE("P", "pressure", 0xffdfa861),
        WIND("W", "wind", 0xffadd0fa),
        PRECIPITATION("R", "precipitation", 0xff7faaff);

        private final String letter;
        private final String key;
        private final int accent;

        Layer(String letter, String key, int accent) {
            this.letter = letter;
            this.key = "auram.map.radar." + key;
            this.accent = accent;
        }
    }

    public WeatherRadar(RegionMapPanel panel, LargeMapScreen map) {
        super(panel);
        this.map = map;
    }

    public void align(int minRegionX, int minRegionZ, int regionSize) {
        this.minRegionX = minRegionX;
        this.minRegionZ = minRegionZ;
        pixelsPerChunk = regionSize / 32f;
        // FTB culls widgets by their scrolled bounds. Cover the viewport and use its map origin to draw.
        setPosAndSize((int) parent.getScrollX(), (int) parent.getScrollY(), parent.width, parent.height);
    }

    @Override
    public boolean checkMouseOver(int x, int y) {
        return false;
    }

    @Override
    public boolean shouldDraw() {
        return layer != null && map.currentDimension().equals(Level.OVERWORLD);
    }

    @Override
    public void draw(GuiGraphics graphics, Theme theme, int x, int y, int width, int height) {
        var view = WeatherClient.radarWindow();
        if (view == null) {
            closeTexture();
            return;
        }
        long now = System.nanoTime();
        if (sampled == null || sampled.id() != view.id() || sampled.radius() != view.radius() || now >= nextRefresh) {
            refresh(view, now);
        }

        int side = sampled.radius() * 2 + 1;
        float left = x - posX + (sampled.x() - sampled.radius() - minRegionX * 32) * pixelsPerChunk;
        float top = y - posY + (sampled.z() - sampled.radius() - minRegionZ * 32) * pixelsPerChunk;
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(left, top, 0);
        pose.scale(pixelsPerChunk, pixelsPerChunk, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            graphics.blit(TEXTURE, 0, 0, side, side, 0, 0, side, side, side, side);
        } finally {
            RenderSystem.disableBlend();
            pose.popPose();
        }
    }

    private void refresh(WeatherNetwork.Window view, long now) {
        int radius = view.radius();
        int side = radius * 2 + 1;
        if (texture == null || cells.length != side * side) {
            closeTexture();
            cells = new int[side * side];
            texture = new DynamicTexture(side, side, false);
            Minecraft.getInstance().getTextureManager().register(TEXTURE, texture);
        }
        WeatherClient.copyRadarCells(view, cells);
        var image = texture.getPixels();
        for (int z = 0; z < side; z++) {
            for (int x = 0; x < side; x++) {
                image.setPixelRGBA(x, z, pixel(layer, cells[z * side + x], x - radius, z - radius, radius));
            }
        }
        texture.upload();
        texture.setFilter(true, false);
        sampled = view;
        nextRefresh = now + REFRESH_NANOS;
    }

    static int pixel(Layer layer, int cell, int dx, int dz, int radius) {
        if (!WeatherCellEncoding.valid(cell)) return 0;
        float limit = radius;
        float inner = limit - Math.max(2.5f, limit * 0.20f);
        float distance = Mth.sqrt(dx * dx + dz * dz);
        float feather = Mth.clamp((limit - distance) / (limit - inner), 0, 1);
        feather *= feather * (3 - 2 * feather);
        float intensity;
        int color;
        switch (layer) {
            case HUMIDITY -> {
                float humidity = WeatherCellEncoding.humidity(cell);
                intensity = 0.30f + 0.70f * humidity;
                color = gradient(0xb07a43, 0x45eadf, humidity);
            }
            case PRESSURE -> {
                float pressure = WeatherCellEncoding.pressure(cell);
                intensity = 0.45f + 0.55f * Math.abs(pressure * 2 - 1);
                color = gradient(0x8957fa, 0xffc050, pressure);
            }
            case WIND -> {
                float x = WeatherCellEncoding.windX(cell);
                float z = WeatherCellEncoding.windZ(cell);
                intensity = Math.min(1, Mth.sqrt(x * x + z * z));
                // Hue proceeds clockwise from east through south, west and north.
                float hue = (float) (Mth.atan2(z, x) / (2 * Math.PI) + 1) % 1;
                color = Mth.hsvToRgb(hue, 0.75f, 1);
            }
            case PRECIPITATION -> {
                intensity = WeatherCellEncoding.precipitation(cell);
                color = gradient(0x44bdeb, 0xff8156, intensity);
            }
            default -> throw new AssertionError(layer);
        }
        int alpha = Math.round(MAX_ALPHA * intensity * feather);
        return (alpha << 24) | ((color & 255) << 16) | (color & 0xff00) | (color >>> 16);
    }

    private static int gradient(int from, int to, float amount) {
        int red = (int) Mth.lerp(amount, from >>> 16, to >>> 16);
        int green = (int) Mth.lerp(amount, from >>> 8 & 255, to >>> 8 & 255);
        int blue = (int) Mth.lerp(amount, from & 255, to & 255);
        return (red << 16) | (green << 8) | blue;
    }

    private void closeTexture() {
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(TEXTURE);
            texture = null;
        }
        cells = null;
        sampled = null;
    }

    @Override
    public void onClosed() {
        closeTexture();
    }

    public Button button(Layer candidate) {
        return new Button(map, Component.translatable(candidate.key), Icon.empty()) {
            @Override
            public boolean shouldDraw() {
                return map.currentDimension().equals(Level.OVERWORLD);
            }

            @Override
            public boolean isEnabled() {
                return shouldDraw();
            }

            @Override
            public void draw(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {
                boolean selected = layer == candidate;
                int border = selected ? candidate.accent : 0xff596d82;
                int fill = selected ? 0xed29495b : isMouseOver() ? 0xe9293749 : 0xd1202a38;
                graphics.fill(x, y, x + w, y + h, border);
                graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
                var font = Minecraft.getInstance().font;
                graphics.drawCenteredString(font, candidate.letter, x + w / 2, y + (h - font.lineHeight) / 2,
                        selected ? 0xffffffff : candidate.accent);
            }

            @Override
            public void addMouseOverText(TooltipList list) {
                list.add(getTitle());
                list.add(Component.translatable(candidate.key + ".legend"));
                if (WeatherClient.radarWindow() == null) {
                    list.add(Component.translatable("auram.map.radar.unavailable"));
                }
            }

            @Override
            public void onClicked(MouseButton button) {
                if (!button.isLeft()) return;
                playClickSound();
                layer = layer == candidate ? null : candidate;
                if (layer == null) closeTexture();
                nextRefresh = 0;
            }
        };
    }
}
