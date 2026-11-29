package art.arcane.auram.client.chat;

import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import org.junit.Test;

import java.util.UUID;

import static org.junit.Assert.*;

public class CompactChatMessageTest {
    private static final GameProfile PLAYER = new GameProfile(UUID.fromString("00000000-0000-0000-0000-000000000001"), "Player");

    @Test
    public void normalChatUsesGrayBodyAndKeepsTheOriginalForLogs() {
        var click = new ClickEvent(ClickEvent.Action.OPEN_URL, "https://example.com");
        var body = Component.literal("Message").withStyle(style -> style.withClickEvent(click));
        var original = Component.translatable("chat.type.text", Component.literal("Display name"), body);
        var chat = (CompactChatMessage) CompactChatMessage.player(original, PLAYER, null);

        assertEquals(original.getString(), chat.getString());
        var compact = chat.display(false).getSiblings();
        assertEquals(3, compact.size());
        assertEquals("Player", compact.get(0).getStyle().getHoverEvent().getValue(HoverEvent.Action.SHOW_TEXT).getString());
        assertEquals(": ", compact.get(1).getString());
        assertEquals(ChatFormatting.GRAY.getColor(), Integer.valueOf(compact.get(2).getStyle().getColor().getValue()));
        assertEquals(click, compact.get(2).getStyle().getClickEvent());
        var revealed = chat.display(true).getSiblings().get(2);
        assertEquals("Player", revealed.getString());
        assertEquals(ChatFormatting.WHITE.getColor(), Integer.valueOf(revealed.getStyle().getColor().getValue()));
    }

    @Test
    public void teamChatUsesItsColorAndKeepsTheAvatarHoverAligned() {
        var party = Component.literal("Party").withStyle(ChatFormatting.AQUA);
        var original = Component.literal("<").append(Component.literal("Player").withStyle(ChatFormatting.YELLOW))
                .append(" @").append(party).append("> ").append("Message");
        var chat = (CompactChatMessage) CompactChatMessage.ftbTeam(original, name -> new PlayerInfo(PLAYER, false),
                team -> team.copy().withStyle(ChatFormatting.GREEN));
        var display = chat.display(false);
        assertEquals("Party: ", display.getSiblings().get(0).getString() + display.getSiblings().get(1).getString());
        assertEquals(ChatFormatting.GREEN.getColor(), Integer.valueOf(display.getSiblings().get(1).getStyle().getColor().getValue()));

        var splitter = new StringSplitter((codepoint, style) -> CompactChatMessage.isAvatar(style, codepoint) ? 9 : 1);
        var line = CompactChatLine.of(display.getVisualOrderText(), chat, splitter);
        assertEquals(7, line.avatarOffset());
        assertEquals("Player", splitter.componentStyleAtWidth(line, 10).getHoverEvent()
                .getValue(HoverEvent.Action.SHOW_TEXT).getString());
        assertNull(splitter.componentStyleAtWidth(line, 16).getHoverEvent());
        assertEquals(-1, CompactChatLine.of(Component.literal("Continuation").getVisualOrderText(), chat, splitter).avatarOffset());
    }

    @Test
    public void unrelatedChatAndFtbSystemEventsKeepTheirOriginalLayout() {
        var whisper = Component.translatable("commands.message.display.incoming", Component.literal("Player"),
                Component.literal("Message"));
        assertSame(whisper, CompactChatMessage.player(whisper, PLAYER, null));

        var system = Component.literal("<").append(Component.literal("System").withStyle(ChatFormatting.LIGHT_PURPLE))
                .append(" @").append("Party").append("> ").append("Player joined");
        assertSame(system, CompactChatMessage.ftbTeam(system, name -> {
            throw new AssertionError("FTB system messages have no player");
        }, team -> team));
    }
}
