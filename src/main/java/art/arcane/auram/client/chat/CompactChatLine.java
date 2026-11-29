package art.arcane.auram.client.chat;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

public record CompactChatLine(FormattedCharSequence content, CompactChatMessage message, int avatarOffset)
        implements FormattedCharSequence {
    public static CompactChatLine of(FormattedCharSequence content, CompactChatMessage message, StringSplitter splitter) {
        boolean[] found = { false };
        float offset = splitter.stringWidth(sink -> content.accept((index, style, codepoint) -> {
            if (CompactChatMessage.isAvatar(style, codepoint)) {
                found[0] = true;
                return false;
            }
            return sink.accept(index, style, codepoint);
        }));
        return new CompactChatLine(content, message, found[0] ? Math.round(offset) : -1);
    }

    @Override
    public boolean accept(FormattedCharSink sink) {
        return content.accept(sink);
    }

    public void drawAvatar(GuiGraphics graphics, int x, int y, int color) {
        if (avatarOffset < 0) return;
        var player = message.playerInfo();
        var skin = player == null ? DefaultPlayerSkin.getDefaultSkin(message.sender().getId()) : player.getSkinLocation();
        graphics.setColor(1, 1, 1, (color >>> 24) / 255.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            PlayerFaceRenderer.draw(graphics, skin, x + avatarOffset, y, 8);
        } finally {
            graphics.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }
    }
}
