package art.arcane.auram.client.chat;

import art.arcane.auram.Auram;
import com.mojang.brigadier.Command;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

import static net.minecraft.commands.Commands.literal;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class BugReportCommand {
    private static final String REPORT_BUG = "--report-bug";

    private BugReportCommand() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(literal("bug").executes(context -> {
            Util.ioPool().execute(BugReportCommand::open);
            return Command.SINGLE_SUCCESS;
        }));
    }

    private static void open() {
        try {
            var process = launcher(System.getenv("AURAM_LAUNCHER_EXE"), Util.getPlatform(), System.getenv("LOCALAPPDATA"))
                    .redirectInput(ProcessBuilder.Redirect.INHERIT)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            process.onExit().thenAccept(exited -> {
                if (exited.exitValue() != 0) failed(new IOException("Launcher exited with code " + exited.exitValue()));
            });
        } catch (IOException | InvalidPathException | SecurityException error) {
            failed(error);
        }
    }

    static ProcessBuilder launcher(String executable, Util.OS platform, String localAppData) throws IOException {
        if (executable != null && !executable.isBlank()) {
            return direct(Path.of(executable));
        }
        if (platform == Util.OS.OSX) {
            return new ProcessBuilder("/usr/bin/open", "-n", "-b", "art.arcane.auram.auramLauncher", "--args", REPORT_BUG);
        }
        if (platform == Util.OS.WINDOWS && localAppData != null) {
            return direct(Path.of(localAppData, "Auram", "auram-launcher.exe"));
        }
        throw new IOException("No Auram launcher location available");
    }

    private static ProcessBuilder direct(Path executable) throws IOException {
        if (!executable.isAbsolute() || executable.getParent() == null) {
            throw new IOException("Expected an absolute Auram launcher path");
        }
        return new ProcessBuilder(executable.toString(), REPORT_BUG).directory(executable.getParent().toFile());
    }

    private static void failed(Exception error) {
        LogUtils.getLogger().warn("Could not open the Auram bug reporter", error);
        var client = Minecraft.getInstance();
        client.execute(() -> client.gui.getChat().addMessage(Component.translatable("auram.bug.launch_failed")));
    }
}
