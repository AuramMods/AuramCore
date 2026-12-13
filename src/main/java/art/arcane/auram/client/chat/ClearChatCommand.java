package art.arcane.auram.client.chat;

import art.arcane.auram.Auram;
import com.mojang.brigadier.Command;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.minecraft.commands.Commands.literal;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class ClearChatCommand {
    private ClearChatCommand() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(literal("clearchat").executes(context -> {
            var chat = Minecraft.getInstance().gui.getChat();
            chat.clearMessages(false);
            chat.resetChatScroll();
            return Command.SINGLE_SUCCESS;
        }));
    }
}
