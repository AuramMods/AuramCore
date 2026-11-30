package art.arcane.auram.client.menu;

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
    private static final int ART_WIDTH = 1536;
    private static final int ART_HEIGHT = 1024;

    private final OriginNetwork.Card card;
    private final Component title;
    private final String descriptionKey;
    private final ResourceLocation artwork;

    OriginDialog(OriginNetwork.Card card) {
        this.card = card;
        title = Component.translatable(card.nameKey());
        descriptionKey = card.nameKey() + ".description";
        artwork = card.id().withPath(path -> "textures/gui/origins/" + path + "_art.png");
    }

    OriginNetwork.Card card() {
        return card;
    }

    ResourceLocation artwork() {
        return artwork;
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

    void render(GuiGraphics graphics, Font font, Layout layout, boolean hasArtwork, float reveal, float progress,
                boolean preparing, boolean retry, int mouseX, int mouseY) {
        if (reveal < 0.02F) return;
        Bounds panel = layout.panel();
        Bounds close = layout.close();
        Bounds start = layout.start();
        int inset = layout.inset();
        int accent = card.color() & 0xffffff;
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), fade(0xb2050711, reveal));
        graphics.fill(panel.x() - 4, panel.y() + 4, panel.right() + 4, panel.bottom() + 8, fade(0xb4000000, reveal));
        graphics.fillGradient(panel.x(), panel.y(), panel.right(), panel.bottom(),
                fade(0xf2000000 | tint(accent, 0.28F), reveal), fade(0xff090f1c, reveal));

        graphics.enableScissor(panel.x(), panel.y(), panel.right(), panel.bottom());
        if (hasArtwork) {
            drawArtwork(graphics, panel, accent, reveal);
        } else {
            int emblem = Math.min(panel.height() * 3 / 5, panel.width() / 3);
            int centerX = panel.x() + panel.width() * 5 / 8;
            int centerY = panel.y() + panel.height() * 2 / 5;
            OriginScreen.glow(graphics, centerX - emblem, centerY - emblem, emblem * 2, emblem * 2, accent, 0.50F * reveal);
            blit(graphics, card.icon(), centerX - emblem / 2, centerY - emblem / 2, emblem, emblem,
                    0, 0, 32, 32, 32, 32, 0xffffff, 0.90F * reveal);
        }
        graphics.fillGradient(panel.x(), panel.y() + panel.height() / 3, panel.right(), panel.bottom(),
                fade(0x00060911, reveal), fade(0xf8060911, reveal));
        graphics.fillGradient(panel.x(), panel.bottom() - Math.min(panel.height(), 78), panel.right(), panel.bottom(),
                fade(0x10060911, reveal), fade(0xe4060911, reveal));
        graphics.disableScissor();
        graphics.renderOutline(panel.x(), panel.y(), panel.width(), panel.height(), fade(0x98000000 | accent, reveal));
        graphics.fill(panel.x() + 1, panel.y() + 1, panel.right() - 1, panel.y() + 2, fade(0x46000000 | accent, reveal));

        if (!preparing) {
            boolean hover = close.contains(mouseX, mouseY);
            graphics.fill(close.x(), close.y(), close.right(), close.bottom(), fade(hover ? 0xee243844 : 0xb50a101a, reveal));
            graphics.renderOutline(close.x(), close.y(), close.width(), close.height(), fade((hover ? 0xc8 : 0x57) << 24 | accent, reveal));
            int crossX = close.x() + close.width() / 2;
            int crossY = close.y() + close.height() / 2;
            for (int offset = -3; offset <= 3; offset++) {
                graphics.fill(crossX + offset, crossY + offset, crossX + offset + 1, crossY + offset + 1, fade(0xfff3f7fc, reveal));
                graphics.fill(crossX + offset, crossY - offset, crossX + offset + 1, crossY - offset + 1, fade(0xfff3f7fc, reveal));
            }
        }

        int textX = panel.x() + inset;
        int textWidth = Math.max(1, start.x() - textX - 12);
        var description = Language.getInstance().has(descriptionKey)
                ? font.split(Component.translatable(descriptionKey), textWidth) : List.<FormattedCharSequence>of();
        int lines = Math.min(description.size(), Math.max(0, (start.bottom() - close.bottom() - 24) / 11));
        int descriptionY = start.bottom() - lines * 11;
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(textX, descriptionY - 19, 0);
        float titleScale = Math.min(1.56F, (float) textWidth / Math.max(1, font.width(title)));
        pose.scale(titleScale, titleScale, 1);
        graphics.drawString(font, title, 0, 0, fade(0xfff7fafc, reveal));
        pose.popPose();
        for (int i = 0; i < lines; i++) {
            graphics.drawString(font, description.get(i), textX, descriptionY + i * 11, fade(0xffd1dce7, reveal));
        }

        boolean hover = !preparing && start.contains(mouseX, mouseY);
        float glow = progress > 0 ? 0.3F + progress * 0.65F : hover ? 0.35F : 0;
        if (glow > 0) {
            OriginScreen.glow(graphics, start.x() - 24, start.y() - 22, start.width() + 48, start.height() + 44,
                    accent, glow * reveal);
        }
        graphics.fillGradient(start.x(), start.y(), start.right(), start.bottom(),
                fade(0xff000000 | tint(accent, hover ? 0.39F : 0.27F), reveal), fade(0xff121c26, reveal));
        if (progress > 0) {
            int end = start.x() + 1 + Math.round((start.width() - 2) * progress);
            graphics.fillGradient(start.x() + 1, start.y() + 1, end, start.bottom() - 1,
                    fade(0xff000000 | tint(accent, 0.66F), reveal), fade(0xff000000 | tint(accent, 0.40F), reveal));
            graphics.fill(start.x() + 1, start.bottom() - 3, end, start.bottom() - 1, fade(0xff000000 | accent, reveal));
        }
        graphics.renderOutline(start.x(), start.y(), start.width(), start.height(),
                fade((hover || progress > 0 ? 0xff : 0xab) << 24 | accent, reveal));
        int center = start.x() + start.width() / 2;
        graphics.drawCenteredString(font, preparing ? PREPARING : START, center,
                start.y() + (preparing ? 11 : 5), fade(0xffffffff, reveal));
        if (!preparing) {
            graphics.drawCenteredString(font, HOLD, center, start.y() + 16, fade(0xffd6e3ed, reveal));
        }
        if (retry) {
            graphics.drawString(font, RETRY, panel.right() - inset - font.width(RETRY), start.y() - 13,
                    fade(0xffffc1ab, reveal));
        }
    }

    private void drawArtwork(GuiGraphics graphics, Bounds panel, int accent, float reveal) {
        float scale = Math.max((float) panel.width() / ART_WIDTH, (float) panel.height() / ART_HEIGHT);
        scale *= 1.02F + 0.10F * (1 - reveal);
        int sourceWidth = Math.min(ART_WIDTH, Math.round(panel.width() / scale));
        int sourceHeight = Math.min(ART_HEIGHT, Math.round(panel.height() / scale));
        blit(graphics, artwork, panel.x(), panel.y(), panel.width(), panel.height(),
                (ART_WIDTH - sourceWidth) * 0.5F, (ART_HEIGHT - sourceHeight) * 0.38F,
                sourceWidth, sourceHeight, ART_WIDTH, ART_HEIGHT, 0xffffff, reveal);
        graphics.fill(panel.x(), panel.y(), panel.right(), panel.bottom(), fade(0x24000000 | tint(accent, 0.46F), reveal));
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

    private static int fade(int argb, float opacity) {
        return Math.round((argb >>> 24) * opacity) << 24 | argb & 0xffffff;
    }

    private static int tint(int rgb, float scale) {
        return Mth.color((rgb >>> 16 & 255) * scale / 255F, (rgb >>> 8 & 255) * scale / 255F, (rgb & 255) * scale / 255F);
    }

    record Bounds(int x, int y, int width, int height) {
        int right() { return x + width; }
        int bottom() { return y + height; }

        boolean contains(double px, double py) {
            return px >= x && px < right() && py >= y && py < bottom();
        }
    }

    record Layout(Bounds panel, Bounds close, Bounds start, int inset) {}
}
