package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.AdaptCore;
import art.arcane.adapt.AdaptEnvironment;
import art.arcane.adapt.mod.AdaptModBootstrap;
import art.arcane.auram.compat.adapt.AdaptManualReload;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AdaptModBootstrap.class, remap = false)
abstract class AdaptReloadCommandMixin {
    @Inject(method = "registerCommands", at = @At("TAIL"))
    private void auram$registerManualReload(CommandDispatcher<CommandSourceStack> dispatcher, CallbackInfo ci) {
        var adapt = dispatcher.getRoot().getChild("adapt");
        if (adapt == null || adapt.getChild("reload") != null) return;
        adapt.addChild(Commands.literal("reload")
                .requires(source -> source.hasPermission(2))
                .executes(context -> auram$reload(context.getSource()))
                .build());
    }

    @Unique
    private static int auram$reload(CommandSourceStack source) {
        var core = AdaptCore.current();
        if (core == null || core.getAdaptServer() == null) {
            source.sendFailure(Component.literal("Adapt is not running."));
            return 0;
        }
        AdaptManualReload reload = (AdaptManualReload) (Object) core.getHotload();
        var result = reload.auram$reloadConfigFiles();
        if (result.rejected().isEmpty()) {
            source.sendSuccess(() -> Component.literal("Reloaded " + result.applied() + " Adapt files."), true);
            return 1;
        }
        var directory = AdaptEnvironment.dataDirectory().toAbsolutePath().normalize();
        source.sendFailure(Component.literal("Reloaded " + result.applied() + " Adapt files. Rejected "
                + result.rejected().size() + ". See the server log for errors."));
        for (var file : result.rejected()) {
            source.sendFailure(Component.literal(directory.relativize(file.toPath().toAbsolutePath().normalize()).toString()));
        }
        return 0;
    }
}
