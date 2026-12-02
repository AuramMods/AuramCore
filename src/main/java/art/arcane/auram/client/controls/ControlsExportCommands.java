package art.arcane.auram.client.controls;

import art.arcane.auram.Auram;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.io.IOException;

import static net.minecraft.commands.Commands.literal;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class ControlsExportCommands {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEXT = InputControlsScreen.TEXT + "export.";

    private ControlsExportCommands() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(literal("auram").then(literal("bindings")
                .then(literal("player").then(literal("->").then(literal("auram")
                        .executes(context -> open(ControlsExport.Mode.PLAYER)))))
                .then(literal("base").then(literal("->").then(literal("auram")
                        .executes(context -> open(ControlsExport.Mode.EFFECTIVE)))))));
    }

    private static boolean localWorld(Minecraft client) {
        var server = client.getSingleplayerServer();
        return client.level != null && client.player != null && server != null && !server.isPublished();
    }

    private static int open(ControlsExport.Mode mode) {
        var client = Minecraft.getInstance();
        if (!localWorld(client)) {
            say(client, "singleplayer");
            return 0;
        }
        var level = client.level;
        var player = client.player;
        var controls = ClientControls.get();
        try {
            var export = controls.previewExport(mode);
            // Chat closes itself after dispatch. Queue the dialog for the next client task.
            client.tell(() -> {
                if (!localWorld(client) || client.level != level || client.player != player) {
                    say(client, "singleplayer");
                    return;
                }
                client.setScreen(new ControlsExportScreen(export, () -> {
                    if (!localWorld(client) || client.level != level || client.player != player) {
                        say(client, "singleplayer");
                        return;
                    }
                    try {
                        say(client, controls.applyExport(export) ? "success" : "stale");
                    } catch (IOException ex) {
                        LOGGER.error("Could not save the Auram controls export", ex);
                        say(client, "failed");
                    }
                }));
            });
            return 1;
        } catch (IOException ex) {
            LOGGER.error("Could not prepare the Auram controls export", ex);
            say(client, "failed");
            return 0;
        }
    }

    private static void say(Minecraft client, String message) {
        client.gui.getChat().addMessage(Component.translatable(TEXT + message));
    }
}
