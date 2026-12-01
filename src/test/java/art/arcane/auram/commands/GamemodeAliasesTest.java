package art.arcane.auram.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.GameModeCommand;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class GamemodeAliasesTest {
    @Test
    public void mirrorsVanillaPermissionsAndAcceptsOptionalTargets() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        GameModeCommand.register(dispatcher);
        AuramCommands.registerGamemodeAliases(dispatcher);
        var vanilla = dispatcher.getRoot().getChild("gamemode");

        for (String alias : new String[]{"gmc", "gms", "gma", "gmsp"}) {
            var command = dispatcher.getRoot().getChild(alias);
            assertNotNull(command);
            for (int permission = 0; permission <= 4; permission++) {
                var source = source(permission);
                assertEquals(vanilla.canUse(source), command.canUse(source));
            }

            var source = source(2);
            var self = dispatcher.parse(alias, source);
            assertTrue(self.getReader().getRemaining().isEmpty());
            assertNotNull(self.getContext().getCommand());

            String targets = "@a[tag=test, limit=2]";
            var other = dispatcher.parse(alias + " " + targets, source);
            assertTrue(other.getReader().getRemaining().isEmpty());
            assertNotNull(other.getContext().getCommand());
            assertEquals(targets, StringArgumentType.getString(other.getContext().build(alias + " " + targets), "targets"));
        }
    }

    private static CommandSourceStack source(int permission) {
        return new CommandSourceStack(CommandSource.NULL, Vec3.ZERO, Vec2.ZERO, null,
                permission, "tester", Component.literal("Tester"), null, null);
    }
}
