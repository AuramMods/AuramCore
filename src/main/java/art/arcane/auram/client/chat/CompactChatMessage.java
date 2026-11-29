package art.arcane.auram.client.chat;

import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.LiteralContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Function;

public record CompactChatMessage(Component original, GameProfile sender, @Nullable PlayerInfo playerInfo,
                                 @Nullable Component team, Component body) implements Component {
    private static final String AVATAR = "\uE000";
    private static final ResourceLocation AVATAR_FONT = new ResourceLocation("auram", "chat_avatar");
    private static final ThreadLocal<Boolean> WRAPPING = new ThreadLocal<>();

    public static Component player(Component original, GameProfile sender, @Nullable PlayerInfo playerInfo) {
        if (!(original.getContents() instanceof TranslatableContents chat) || !original.getSiblings().isEmpty()) {
            return original;
        }
        Object[] args = chat.getArgs();
        return switch (chat.getKey()) {
            case "chat.type.text" -> args.length == 2 && args[1] instanceof Component body
                    ? new CompactChatMessage(original, sender, playerInfo, null, body) : original;
            case "chat.type.team.text", "chat.type.team.sent" -> args.length == 3
                    && args[0] instanceof Component team && args[2] instanceof Component body
                    ? new CompactChatMessage(original, sender, playerInfo, team, body) : original;
            default -> original;
        };
    }

    public static Component ftbTeam(Component original, Function<String, PlayerInfo> playerByName,
                                    Function<Component, Component> colorTeam) {
        List<Component> parts = original.getSiblings();
        if (!(original.getContents() instanceof LiteralContents root) || !root.text().equals("<")
                || parts.size() != 5 || !isLiteral(parts.get(1), " @") || !isLiteral(parts.get(3), "> ")
                || !(parts.get(0).getContents() instanceof LiteralContents name)
                || !parts.get(0).getSiblings().isEmpty()
                || !Style.EMPTY.withColor(ChatFormatting.YELLOW).equals(parts.get(0).getStyle())) {
            return original;
        }
        PlayerInfo sender = playerByName.apply(name.text());
        return sender == null ? original
                : new CompactChatMessage(original, sender.getProfile(), sender, colorTeam.apply(parts.get(2)), parts.get(4));
    }

    private static boolean isLiteral(Component part, String value) {
        return part.getContents() instanceof LiteralContents literal && literal.text().equals(value)
                && part.getSiblings().isEmpty();
    }

    public Component display(boolean revealName) {
        var line = Component.empty();
        if (team != null) {
            line.append(team);
            line.append(Component.literal(": ").withStyle(Style.EMPTY.withColor(team.getStyle().getColor())));
        }
        var name = Component.literal(sender.getName()).withStyle(team == null ? ChatFormatting.WHITE : ChatFormatting.GRAY);
        line.append(Component.literal(AVATAR).withStyle(Style.EMPTY.withFont(AVATAR_FONT)
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, name))));
        if (revealName) line.append(" ").append(name);
        return line.append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                .append(body.copy().withStyle(ChatFormatting.GRAY));
    }

    static boolean isAvatar(Style style, int codepoint) {
        return codepoint == AVATAR.charAt(0) && AVATAR_FONT.equals(style.getFont());
    }

    public static boolean isWrapping() {
        return Boolean.TRUE.equals(WRAPPING.get());
    }

    public static void whileWrapping(Runnable wrap) {
        if (isWrapping()) {
            wrap.run();
            return;
        }
        WRAPPING.set(true);
        try {
            wrap.run();
        } finally {
            WRAPPING.remove();
        }
    }

    // Keep the original component for console logs and any non-HUD consumers of chat history.
    @Override public Style getStyle() { return original.getStyle(); }
    @Override public ComponentContents getContents() { return original.getContents(); }
    @Override public List<Component> getSiblings() { return original.getSiblings(); }
    @Override public FormattedCharSequence getVisualOrderText() { return original.getVisualOrderText(); }
}
