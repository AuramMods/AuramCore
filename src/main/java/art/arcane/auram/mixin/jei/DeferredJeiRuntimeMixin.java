package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import com.llamalad7.mixinextras.sugar.Local;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.common.Internal;
import mezz.jei.core.util.LoggedTimer;
import mezz.jei.library.config.EditModeConfig;
import mezz.jei.library.load.PluginCaller;
import mezz.jei.library.load.PluginLoader;
import mezz.jei.library.load.registration.RuntimeRegistration;
import mezz.jei.library.recipes.RecipeManager;
import mezz.jei.library.runtime.JeiHelpers;
import mezz.jei.library.runtime.JeiRuntime;
import mezz.jei.library.startup.JeiStarter;
import mezz.jei.library.startup.StartData;
import mezz.jei.common.config.ConfigManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Pseudo
@Mixin(value = JeiStarter.class, remap = false)
abstract class DeferredJeiRuntimeMixin {
    @Shadow @Final private StartData data;
    @Shadow @Final private List<IModPlugin> plugins;
    @Shadow @Final private ConfigManager configManager;

    @Inject(method = "start", cancellable = true, at = @At(value = "INVOKE", target =
            "Lmezz/jei/library/load/PluginLoader;createRecipeTransferManager(Ljava/util/List;"
                    + "Lmezz/jei/library/runtime/JeiHelpers;Lmezz/jei/common/network/IConnectionToServer;)"
                    + "Lmezz/jei/api/recipe/transfer/IRecipeTransferManager;"))
    private void auram$waitForRecipeIndex(CallbackInfo ci, @Local LoggedTimer totalTime,
                                          @Local EditModeConfig editMode, @Local IIngredientManager ingredients,
                                          @Local JeiHelpers helpers, @Local RecipeManager recipes) {
        if (!JeiStartWork.isExecuting()) return;
        JeiStartWork.later(() -> auram$buildRuntime(totalTime, editMode, ingredients, helpers, recipes));
        ci.cancel();
    }

    @Unique
    private void auram$buildRuntime(LoggedTimer totalTime, EditModeConfig editMode, IIngredientManager ingredients,
                                    JeiHelpers helpers, RecipeManager recipes) {
        var transfers = PluginLoader.createRecipeTransferManager(plugins, helpers, data.serverConnection());
        var screens = PluginLoader.createGuiScreenHelper(plugins, helpers, ingredients);
        var registration = new RuntimeRegistration(recipes, helpers, editMode, ingredients, transfers, screens);
        for (IModPlugin plugin : plugins) {
            JeiStartWork.later(() ->
                    PluginCaller.callOnPlugins("Registering Runtime", List.of(plugin), p -> p.registerRuntime(registration)));
        }
        JeiStartWork.later(() -> {
            var runtime = new JeiRuntime(recipes, ingredients, data.keyBindings(), helpers, screens, transfers, editMode,
                    registration.getIngredientListOverlay(), registration.getBookmarkOverlay(), registration.getRecipesGui(),
                    registration.getIngredientFilter(), configManager);
            PluginCaller.callOnPlugins("Sending Runtime", plugins, plugin -> plugin.onRuntimeAvailable(runtime));
            Internal.setRuntime(runtime);
            totalTime.stop();
        });
    }
}
