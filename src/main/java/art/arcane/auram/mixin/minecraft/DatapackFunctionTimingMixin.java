package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.internal.util.DatapackFunctionEvent;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.commands.CommandFunction;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.ServerFunctionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Mixin(ServerFunctionManager.class)
public abstract class DatapackFunctionTimingMixin {
    @WrapOperation(
            method = "execute(Lnet/minecraft/commands/CommandFunction;Lnet/minecraft/commands/CommandSourceStack;Lnet/minecraft/server/ServerFunctionManager$TraceCallbacks;)I",
            at = @At(value = "INVOKE", target =
                    "Lnet/minecraft/server/ServerFunctionManager$ExecutionContext;runTopCommand(Lnet/minecraft/commands/CommandFunction;Lnet/minecraft/commands/CommandSourceStack;)I"))
    private int auram$recordRootFunction(@Coerce Object context, CommandFunction function,
                                         CommandSourceStack source, Operation<Integer> original) {
        if (!DatapackFunctionEvent.recording()) return original.call(context, function, source);

        var event = new DatapackFunctionEvent();
        event.begin();
        try {
            event.commands = original.call(context, function, source);
            return event.commands;
        } finally {
            event.end();
            if (event.shouldCommit()) {
                event.function = function.getId().toString();
                event.tick = source.getServer().getTickCount();
                event.commit();
            }
        }
    }
}
