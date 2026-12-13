package art.arcane.auram.map.client;

import art.arcane.auram.AuramConfig;
import art.arcane.auram.weather.WeatherNetwork;
import art.arcane.auram.weather.WeatherRadarLayer;
import art.arcane.auram.weather.client.WeatherClient;
import art.arcane.auram.weather.client.WeatherRadarTexture;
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
import net.minecraft.network.chat.Component;

public final class WeatherRadar extends Widget {
    private final LargeMapScreen map;
    private int minRegionX;
    private int minRegionZ;
    private float pixelsPerChunk;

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
        var layer = WeatherRadarTexture.visibleLayer();
        var view = WeatherClient.radarWindow(layer == WeatherRadarLayer.FLUX);
        return view != null && map.currentDimension().equals(view.dimension())
                && layer != WeatherRadarLayer.OFF;
    }

    @Override
    public void draw(GuiGraphics graphics, Theme theme, int x, int y, int width, int height) {
        var sampled = WeatherRadarTexture.snapshot();
        if (sampled == null) return;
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
            WeatherRadarTexture.drawMapPixels(graphics, side);
        } finally {
            RenderSystem.disableBlend();
            pose.popPose();
        }
    }

    public Button button(WeatherRadarLayer candidate) {
        return new Button(map, Component.translatable(candidate.titleKey), Icon.empty()) {
            @Override
            public boolean shouldDraw() {
                var dimension = map.currentDimension();
                boolean dust = WeatherNetwork.isDustDimension(dimension);
                var view = WeatherClient.radarWindow(false);
                boolean localWeather = view != null && view.dimension().equals(dimension);
                return (candidate == WeatherRadarLayer.FLUX || dust || localWeather || WeatherNetwork.isPrecipitationDimension(dimension))
                        && candidate.available(dust) && WeatherRadarTexture.canUse(candidate);
            }

            @Override
            public boolean isEnabled() {
                return shouldDraw();
            }

            @Override
            public void draw(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {
                boolean selected = AuramConfig.CLIENT.weatherRadarLayer.get() == candidate;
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
                String key = candidate == WeatherRadarLayer.HABOOB && WeatherNetwork.sandstormPlanet(map.currentDimension()) != null
                        ? "auram.map.radar.sandstorm" : candidate.titleKey;
                list.add(Component.translatable(key));
                list.add(Component.translatable(key + ".legend"));
                if (WeatherClient.radarWindow(candidate == WeatherRadarLayer.FLUX) == null) {
                    list.add(Component.translatable("auram.map.radar.unavailable"));
                }
            }

            @Override
            public void onClicked(MouseButton button) {
                if (!button.isLeft() || !isEnabled()) return;
                playClickSound();
                WeatherRadarTexture.toggle(candidate);
            }
        };
    }
}
