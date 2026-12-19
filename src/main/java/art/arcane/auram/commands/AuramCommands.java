package art.arcane.auram.commands;

import art.arcane.auram.origin.OriginReset;
import art.arcane.auramchaos.commands.ChaosCommands;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class AuramCommands {

    @SubscribeEvent
    public void onCommandsRegister(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        OriginReset.register(dispatcher);
        registerGamemodeAliases(dispatcher);
        ChaosCommands.register(dispatcher);
    }

    static void registerGamemodeAliases(CommandDispatcher<CommandSourceStack> dispatcher) {
        var gamemode = dispatcher.getRoot().getChild("gamemode");
        if (gamemode == null) return;
        registerGamemodeAlias(dispatcher, gamemode, "gmc", "creative");
        registerGamemodeAlias(dispatcher, gamemode, "gms", "survival");
        registerGamemodeAlias(dispatcher, gamemode, "gma", "adventure");
        registerGamemodeAlias(dispatcher, gamemode, "gmsp", "spectator");
    }

    private static void registerGamemodeAlias(CommandDispatcher<CommandSourceStack> dispatcher,
                                              CommandNode<CommandSourceStack> gamemode, String alias, String mode) {
        String command = "gamemode " + mode;
        dispatcher.register(Commands.literal(alias)
                .requires(gamemode::canUse)
                .executes(context -> forward(context.getSource(), command))
                .then(Commands.argument("targets", StringArgumentType.greedyString())
                        .executes(context -> forward(context.getSource(),
                                command + " " + StringArgumentType.getString(context, "targets")))));
    }

    private static int forward(CommandSourceStack source, String command) {
        return source.getServer().getCommands().performPrefixedCommand(source, command);
    }
}
