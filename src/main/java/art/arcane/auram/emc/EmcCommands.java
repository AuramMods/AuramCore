package art.arcane.auram.emc;

import art.arcane.auram.emc.extract.EmcCensus;
import art.arcane.auram.emc.extract.RecipeDump;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class EmcCommands {
    @SubscribeEvent
    public void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("auram")
                .then(Commands.literal("emc")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("dump").executes(context -> {
                            CommandSourceStack source = context.getSource();
                            try {
                                var dir = RecipeDump.write(source.getServer());
                                source.sendSuccess(() -> Component.literal("EMC dump written to " + dir), true);
                                return 1;
                            } catch (Exception e) {
                                source.sendFailure(Component.literal("EMC dump failed: " + e));
                                return 0;
                            }
                        }))
                        .then(Commands.literal("probe").requires(source -> source.hasPermission(4)).executes(context -> {
                            var server = context.getSource().getServer();
                            String started = EmcProbe.start(server, message -> server.execute(() -> server.sendSystemMessage(Component.literal(message))));
                            context.getSource().sendSuccess(() -> Component.literal(started), true);
                            return 1;
                        }))
                        .then(Commands.literal("audit").executes(context -> {
                            art.arcane.auram.emc.core.EconomyRun run;
                            try {
                                var server = context.getSource().getServer();
                                // Re-extract live recipes (after a KubeJS reload too) and solve without the cache.
                                run = EmcEconomy.solve(server.getRecipeManager(), server.registryAccess());
                            } catch (Exception e) {
                                context.getSource().sendFailure(Component.literal("EMC solve failed: " + e));
                                return 0;
                            }
                            try {
                                run.writeReport(EmcEconomy.configDir().resolve("report"));
                            } catch (Exception e) {
                                context.getSource().sendFailure(Component.literal("EMC report failed: " + e));
                            }
                            var a = run.audit;
                            context.getSource().sendSuccess(() -> Component.literal(String.format(
                                    "EMC audit: %d/%d priced (%.1f%%), %d strict exploits, %d dupe cycles, solve %d ms; report in config/auram/emc/report",
                                    a.priced, a.obtainable, a.coverage() * 100, a.exploits.size(), run.model.solver.dupeReports.size(), run.model.solveMillis)), false);
                            return a.exploits.isEmpty() ? 1 : 0;
                        }))
                        .then(Commands.literal("census")
                                .executes(context -> census(context.getSource(), 2, 10, true))
                                .then(Commands.literal("worldgen")
                                        .executes(context -> census(context.getSource(), 2, 10, false))
                                        .then(Commands.argument("patches", IntegerArgumentType.integer(1, 256))
                                                .then(Commands.argument("size", IntegerArgumentType.integer(1, 32))
                                                        .executes(context -> census(context.getSource(),
                                                                IntegerArgumentType.getInteger(context, "patches"),
                                                                IntegerArgumentType.getInteger(context, "size"), false)))))
                                .then(Commands.argument("patches", IntegerArgumentType.integer(1, 256))
                                        .then(Commands.argument("size", IntegerArgumentType.integer(1, 32))
                                                .executes(context -> census(context.getSource(),
                                                        IntegerArgumentType.getInteger(context, "patches"),
                                                        IntegerArgumentType.getInteger(context, "size"), true)))))));
    }

    private static int census(CommandSourceStack source, int patches, int size, boolean staticData) {
        try {
            var server = source.getServer();
            String started = EmcCensus.start(server, patches, size, staticData, message -> server.execute(() ->
                    server.sendSystemMessage(Component.literal(message))));
            source.sendSuccess(() -> Component.literal(started), true);
            return 1;
        } catch (Exception e) {
            source.sendFailure(Component.literal("EMC census failed: " + e));
            return 0;
        }
    }
}
