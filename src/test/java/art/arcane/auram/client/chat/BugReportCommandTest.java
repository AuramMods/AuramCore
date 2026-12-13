package art.arcane.auram.client.chat;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import org.junit.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.*;

public class BugReportCommandTest {
    @Test
    public void registersAnUnrestrictedClientLiteralWithoutArguments() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        BugReportCommand.register(new RegisterClientCommandsEvent(dispatcher, null));
        var bug = dispatcher.getRoot().getChild("bug");
        assertNotNull(bug.getCommand());
        assertTrue(bug.canUse(null));
        assertTrue(bug.getChildren().isEmpty());
    }

    @Test
    public void forwardsOnlyTheFlagToTheActualLauncherEvenWithSpaces() throws IOException {
        var executable = Path.of("Custom Launcher & Games", "Auram 雪").toAbsolutePath();
        var launch = BugReportCommand.launcher(executable.toString(), Util.OS.WINDOWS, null);
        assertEquals(List.of(executable.toString(), "--report-bug"), launch.command());
        assertEquals(executable.getParent().toFile(), launch.directory());
    }

    @Test
    public void supportsOtherClientsThroughTheInstalledMacAndWindowsApps() throws IOException {
        assertEquals(List.of("/usr/bin/open", "-n", "-b", "art.arcane.auram.auramLauncher", "--args", "--report-bug"),
                BugReportCommand.launcher(null, Util.OS.OSX, null).command());
        var local = Path.of("Local AppData").toAbsolutePath();
        assertEquals(List.of(local.resolve("Auram").resolve("auram-launcher.exe").toString(), "--report-bug"),
                BugReportCommand.launcher(null, Util.OS.WINDOWS, local.toString()).command());
        assertThrows(IOException.class, () -> BugReportCommand.launcher(null, Util.OS.LINUX, null));
        assertThrows(IOException.class, () -> BugReportCommand.launcher("relative.exe", Util.OS.WINDOWS, null));
    }
}
