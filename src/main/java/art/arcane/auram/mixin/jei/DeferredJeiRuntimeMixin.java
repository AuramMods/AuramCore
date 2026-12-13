package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.PreparedJeiPlugins;
import art.arcane.auram.client.jei.JeiStartWork;
import art.arcane.auram.client.jei.JeiVanillaIngredients;
import com.llamalad7.mixinextras.sugar.Local;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.common.Internal;
import mezz.jei.common.config.IIngredientFilterConfig;
import mezz.jei.common.platform.Services;
import mezz.jei.common.util.StackHelper;
import mezz.jei.core.util.LoggedTimer;
import mezz.jei.api.helpers.IColorHelper;
import mezz.jei.library.config.EditModeConfig;
import mezz.jei.library.config.ModIdFormatConfig;
import mezz.jei.library.config.RecipeCategorySortingConfig;
import mezz.jei.library.focus.FocusFactory;
import mezz.jei.library.ingredients.subtypes.SubtypeManager;
import mezz.jei.library.load.PluginCaller;
import mezz.jei.library.load.PluginLoader;
import mezz.jei.library.load.registration.RuntimeRegistration;
import mezz.jei.library.recipes.RecipeManager;
import mezz.jei.library.plugins.vanilla.VanillaPlugin;
import mezz.jei.library.runtime.JeiHelpers;
import mezz.jei.library.runtime.JeiRuntime;
import mezz.jei.library.startup.JeiStarter;
import mezz.jei.library.startup.StartData;
import mezz.jei.common.config.ConfigManager;
import net.minecraft.world.item.ItemStack;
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

    @Shadow @Final private ModIdFormatConfig modIdFormatConfig;
    @Shadow @Final private RecipeCategorySortingConfig recipeCategorySortingConfig;
    @Shadow @Final private VanillaPlugin vanillaPlugin;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$discoverRegistrations(StartData data, CallbackInfo ci) {
        PreparedJeiPlugins.discover(plugins);
    }

    @Inject(method = "start", cancellable = true, at = @At(value = "INVOKE", target =
            "Lmezz/jei/library/load/PluginLoader;registerIngredients(Lmezz/jei/library/startup/StartData;"
                    + "Lmezz/jei/library/ingredients/subtypes/SubtypeManager;Lmezz/jei/api/helpers/IColorHelper;"
                    + "Lmezz/jei/common/config/IIngredientFilterConfig;)Lmezz/jei/api/runtime/IIngredientManager;"))
    private void auram$prepareVanillaIngredients(CallbackInfo ci, @Local LoggedTimer totalTime, @Local IColorHelper color,
                                                @Local IIngredientFilterConfig ingredientConfig, @Local SubtypeManager subtypes) {
        if (!JeiStartWork.isExecuting()) return;
        List<ItemStack> items = JeiVanillaIngredients.prepare(new StackHelper(subtypes));
        JeiStartWork.later(() -> auram$registerIngredients(totalTime, color, ingredientConfig, subtypes, items));
        ci.cancel();
    }

    @Unique
    private void auram$registerIngredients(LoggedTimer totalTime, IColorHelper color,
                                           IIngredientFilterConfig config, SubtypeManager subtypes, List<ItemStack> items) {
        var ingredients = JeiVanillaIngredients.withPrepared(items,
                () -> PluginLoader.registerIngredients(data, subtypes, color, config));
        var configDir = Services.PLATFORM.getConfigHelper().createJeiConfigDir();
        var editMode = new EditModeConfig(new EditModeConfig.FileSerializer(configDir.resolve("blacklist.cfg")), ingredients);
        var focus = new FocusFactory(ingredients);
        var helpers = PluginLoader.createJeiHelpers(modIdFormatConfig, color, editMode, focus, ingredients, subtypes);
        var recipes = PluginLoader.createRecipeManager(plugins, vanillaPlugin, recipeCategorySortingConfig, helpers, ingredients);
        JeiStartWork.later(() -> auram$buildRuntime(totalTime, editMode, ingredients, helpers, recipes));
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
            for (IModPlugin plugin : plugins) {
                JeiStartWork.later(() -> PluginCaller.callOnPlugins(
                        "Sending Runtime", List.of(plugin), p -> p.onRuntimeAvailable(runtime)));
            }
            JeiStartWork.later(() -> {
                JeiStartWork.publishRuntime();
                Internal.setRuntime(runtime);
                totalTime.stop();
            });
        });
    }
}
