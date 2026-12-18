package art.arcane.auram.client.origin;

import art.arcane.auram.origin.OriginNetwork;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.List;

final class OriginDialog {
    private static final Component START = Component.translatable("gui.auram.origin.start");
    private static final Component HOLD = Component.translatable("gui.auram.origin.hold_to_start");
    private static final Component PREPARING = Component.translatable("gui.auram.origin.preparing");
    private static final Component RETRY = Component.translatable("gui.auram.origin.try_again");
    private static final int PANEL_RADIUS = 12;
    private static final int CLOSE_RADIUS = 6;
    private static final int START_RADIUS = 8;
    static final int ART_WIDTH = 1536;
    static final int ART_HEIGHT = 1024;

    private final OriginNetwork.Card card;
    private final Component title;

    OriginDialog(OriginNetwork.Card card) {
        this.card = card;
        title = Component.translatable(card.nameKey());
    }

    OriginNetwork.Card card() {
        return card;
    }

    static ResourceLocation artworkFor(OriginNetwork.Card card) {
        return card.id().withPath(path -> "textures/gui/origins/" + path + "_art.png");
    }

    static Layout layout(int width, int height, float reveal) {
        int w = Math.max(1, Math.min(556, width - 28));
        int h = Math.max(1, Math.min(Math.min(346, height - 24), Math.round(w * 0.65F)));
        int x = (width - w) / 2;
        int y = (height - h) / 2 + Math.round(16 * (1 - reveal));
        var panel = new Bounds(x, y, w, h);
        int inset = Math.min(18, w / 13);
        int buttonWidth = Math.min(126, w / 3);
        var start = new Bounds(panel.right() - inset - buttonWidth, panel.bottom() - inset - 30, buttonWidth, 30);
        var close = new Bounds(x + inset, y + inset, 20, 20);
        return new Layout(panel, close, start, inset);
    }

    void render(GuiGraphics graphics, Font font, Layout layout, Scene scene, float reveal, float progress,
                float artworkProgress, boolean preparing, boolean retry, int accent, int mouseX, int mouseY) {
        if (reveal < 0.02F) return;
        Bounds panel = layout.panel();
        Bounds close = layout.close();
        Bounds start = layout.start();
        int inset = layout.inset();
        int primaryText = OriginShapes.blend(accent, 0xffffff, 0.86F);
        int secondaryText = OriginShapes.blend(accent, 0xffffff, 0.67F);
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), fade(0x98000000 | tint(accent, 0.12F), reveal));
        var shadow = new Bounds(panel.x() - 4, panel.y() + 4, panel.width() + 8, panel.height() + 4);
        int shadowColor = fade(0xb4000000, reveal);
        OriginShapes.gradient(graphics, shadow, PANEL_RADIUS + 2, shadowColor, shadowColor);
        OriginShapes.gradient(graphics, panel, PANEL_RADIUS,
                fade(0xf2000000 | tint(accent, 0.28F), reveal), fade(0xff090f1c, reveal));
        if (scene.artwork().current() != null) {
            drawArtwork(graphics, scene.artwork(), panel, accent, reveal, artworkProgress);
        } else {
            graphics.enableScissor(panel.x() + PANEL_RADIUS, panel.y(), panel.right() - PANEL_RADIUS, panel.bottom());
            int emblem = Math.min(panel.height() * 3 / 5, panel.width() / 3);
            int centerX = panel.x() + panel.width() * 5 / 8;
            int centerY = panel.y() + panel.height() * 2 / 5;
            OriginScreen.glow(graphics, centerX - emblem, centerY - emblem, emblem * 2, emblem * 2, accent, 0.50F * reveal);
            blit(graphics, card.icon(), centerX - emblem / 2, centerY - emblem / 2, emblem, emblem,
                    0, 0, 32, 32, 32, 32, 0xffffff, 0.90F * reveal);
            graphics.disableScissor();
        }
        int shade = tint(accent, 0.10F);
        OriginShapes.gradient(graphics, panel.bottomSection(panel.height() * 2 / 3), PANEL_RADIUS,
                fade(shade, reveal), fade(0xf8000000 | shade, reveal));
        OriginShapes.gradient(graphics, panel.bottomSection(78), PANEL_RADIUS,
                fade(0x10000000 | shade, reveal), fade(0xe4000000 | shade, reveal));
        OriginShapes.outline(graphics, panel, PANEL_RADIUS, fade(0xa8000000 | accent, reveal));

        if (!preparing) {
            boolean hover = layout.isCloseAt(mouseX, mouseY);
            int x = close.x() + close.width() / 2;
            int y = close.y() + close.height() / 2;
            if (hover) OriginScreen.glow(graphics, x - 13, y - 13, 26, 26, accent, 0.65F * reveal);
            drawCross(graphics, x + 1, y + 1, fade(0xb8000000, reveal));
            drawCross(graphics, x, y, fade(0xff000000 | (hover ? 0xffffff : primaryText), reveal));
        }

        int textX = panel.x() + inset;
        int textWidth = Math.max(1, start.x() - textX - 12);
        String descriptionKey = scene.description().nameKey() + ".description";
        var description = Language.getInstance().has(descriptionKey)
                ? font.split(Component.translatable(descriptionKey), textWidth) : List.<FormattedCharSequence>of();
        int lines = Math.min(description.size(), Math.max(0, (start.bottom() - close.bottom() - 24) / 11));
        int descriptionY = start.bottom() - lines * 11;
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(textX, descriptionY - 19, 0);
        float titleScale = Math.min(1.56F, (float) textWidth / Math.max(1, font.width(title)));
        pose.scale(titleScale, titleScale, 1);
        graphics.drawString(font, title, 0, 0, fade(0xff000000 | primaryText, reveal));
        pose.popPose();
        for (int i = 0; i < lines; i++) {
            graphics.drawString(font, description.get(i), textX, descriptionY + i * 11, fade(0xff000000 | secondaryText, reveal));
        }

        boolean hover = !preparing && layout.isStartAt(mouseX, mouseY);
        float glow = progress > 0 ? 0.3F + progress * 0.65F : hover ? 0.35F : 0;
        if (glow > 0) {
            graphics.enableScissor(panel.x() + PANEL_RADIUS, panel.y(), panel.right() - PANEL_RADIUS, panel.bottom());
            OriginScreen.glow(graphics, start.x() - 24, start.y() - 22, start.width() + 48, start.height() + 44,
                    accent, glow * reveal);
            graphics.disableScissor();
        }
        OriginShapes.gradient(graphics, start, START_RADIUS,
                fade(0xff000000 | tint(accent, hover ? 0.39F : 0.27F), reveal),
                fade(0xff000000 | tint(accent, 0.16F), reveal));
        if (progress > 0 && start.width() > 2) {
            var inside = start.inset(1);
            int end = inside.x() + Math.round(inside.width() * progress);
            if (end > inside.x()) {
                graphics.enableScissor(inside.x(), inside.y(), end, inside.bottom());
                OriginShapes.gradient(graphics, inside, START_RADIUS - 1,
                        fade(0xff000000 | tint(accent, 0.58F), reveal), fade(0xff000000 | tint(accent, 0.38F), reveal));
                graphics.disableScissor();
            }
        }
        OriginShapes.outline(graphics, start, START_RADIUS,
                fade((hover || progress > 0 ? 0xff : 0xac) << 24 | accent, reveal));
        int center = start.x() + start.width() / 2;
        graphics.drawCenteredString(font, preparing ? PREPARING : START, center,
                start.y() + (preparing ? 11 : 5), fade(0xff000000 | primaryText, reveal));
        if (!preparing) {
            graphics.drawCenteredString(font, HOLD, center, start.y() + 16, fade(0xff000000 | secondaryText, reveal));
        }
        if (retry) {
            graphics.drawString(font, RETRY, panel.right() - inset - font.width(RETRY), start.y() - 13,
                    fade(0xffffc1ab, reveal));
        }
    }

    private static void drawCross(GuiGraphics graphics, int x, int y, int color) {
        for (int offset = -3; offset <= 3; offset++) {
            graphics.fill(x + offset, y + offset, x + offset + 1, y + offset + 1, color);
            graphics.fill(x + offset, y - offset, x + offset + 1, y - offset + 1, color);
        }
    }

    private static void drawArtwork(GuiGraphics graphics, Artwork artwork, Bounds panel, int accent, float reveal, float progress) {
        float ramp = holdRamp(progress);
        float scale = Math.max((float) panel.width() / ART_WIDTH, (float) panel.height() / ART_HEIGHT);
        scale *= (1.02F + 0.10F * (1 - reveal)) * (1 + 0.65F * ramp);
        float u = Math.min(1, panel.width() / scale / ART_WIDTH);
        float v = Math.min(1, panel.height() / scale / ART_HEIGHT);
        artwork.draw(graphics, panel, PANEL_RADIUS, (1 - u) * 0.5F, (1 - v) * 0.38F, u, v, reveal, 16 * ramp / scale);
        int tint = fade(0x24000000 | tint(accent, 0.46F), reveal);
        OriginShapes.gradient(graphics, panel, PANEL_RADIUS, tint, tint);
    }

    record Scene(OriginNetwork.Card description, Artwork artwork) {}

    record Artwork(ResourceLocation current, ResourceLocation incoming, float mix) {
        Artwork(ResourceLocation current) {
            this(current, null, 0);
        }

        void draw(GuiGraphics graphics, Bounds bounds, int radius, float u, float v, float spanU, float spanV,
                  float opacity, float blur) {
            if (current == null) return;
            OriginShapes.artwork(graphics, current, bounds, radius, u, v, spanU, spanV, opacity, blur);
            if (incoming != null && mix > 0) {
                OriginShapes.artwork(graphics, incoming, bounds, radius, u, v, spanU, spanV, opacity * mix, blur);
            }
        }
    }

    static float holdRamp(float progress) {
        return (float) ((Math.pow(2, 6 * Mth.clamp(progress, 0, 1)) - 1) / 63);
    }

    static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y, int w, int h,
                     float u, float v, int sourceWidth, int sourceHeight, int textureWidth, int textureHeight,
                     int rgb, float opacity) {
        if (w <= 0 || h <= 0) return;
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.setColor((rgb >>> 16 & 255) / 255F, (rgb >>> 8 & 255) / 255F, (rgb & 255) / 255F, opacity);
        graphics.blit(texture, x, y, w, h, u, v, sourceWidth, sourceHeight, textureWidth, textureHeight);
        graphics.flush();
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    static int fade(int argb, float opacity) {
        return Math.round((argb >>> 24) * opacity) << 24 | argb & 0xffffff;
    }

    static int tint(int rgb, float scale) {
        return Mth.color((rgb >>> 16 & 255) * scale / 255F, (rgb >>> 8 & 255) * scale / 255F, (rgb & 255) * scale / 255F);
    }

    record Bounds(int x, int y, int width, int height) {
        int right() { return x + width; }
        int bottom() { return y + height; }

        Bounds inset(int amount) {
            return new Bounds(x + amount, y + amount, width - 2 * amount, height - 2 * amount);
        }

        Bounds bottomSection(int height) {
            int size = Math.min(height, this.height);
            return new Bounds(x, bottom() - size, width, size);
        }

        boolean contains(double px, double py) {
            return contains(px, py, 0);
        }

        boolean contains(double px, double py, int radius) {
            if (px < x || px >= right() || py < y || py >= bottom()) return false;
            double r = Math.min(radius, Math.min(width, height) * 0.5);
            double dx = px - Mth.clamp(px, x + r, right() - r);
            double dy = py - Mth.clamp(py, y + r, bottom() - r);
            return dx * dx + dy * dy <= r * r;
        }
    }

    record Layout(Bounds panel, Bounds close, Bounds start, int inset) {
        boolean isCloseAt(double x, double y) { return close.contains(x, y, CLOSE_RADIUS); }
        boolean isStartAt(double x, double y) { return start.contains(x, y, START_RADIUS); }
    }
}
