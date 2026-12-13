package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import art.arcane.auram.client.jei.PreparedJeiPlugins;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.api.IModPlugin;
import mezz.jei.library.load.PluginLoader;
import mezz.jei.library.plugins.vanilla.VanillaPlugin;
import mezz.jei.library.recipes.RecipeManagerInternal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

@Pseudo
@Mixin(value = PluginLoader.class, remap = false)
abstract class DeferredJeiRecipesMixin {
    // These callbacks only submit recipe lists. Their indexes can be populated after their
    // callback returns, before JEI moves on to the next plugin.
    @Unique
    private static final Set<String> AURAM_BATCHED_PLUGINS = Set.of(
            "com.simibubi.create.compat.jei.CreateJEI",
            "com.buuz135.industrial.plugin.jei.JEICustomPlugin",
            "slimeknights.tconstruct.plugin.jei.JEIPlugin",
            "net.yiran.jei_enchants.jei.JeiEnchantsPlugin",
            "appeng.integration.modules.jei.JEIPlugin",
            "jeresources.jei.JEIConfig");
    @WrapOperation(method = "lambda$createRecipeManager$11", at = @At(value = "INVOKE",
            target = "Lmezz/jei/api/IModPlugin;registerRecipeCatalysts(Lmezz/jei/api/registration/IRecipeCatalystRegistration;)V"))
    private static void auram$bindCatalysts(IModPlugin plugin, IRecipeCatalystRegistration registration, Operation<Void> original) {
        if (!PreparedJeiPlugins.bindCatalysts(plugin, registration)) original.call(plugin, registration);
    }

    @WrapOperation(method = "lambda$createRecipeManager$13", at = @At(value = "INVOKE",
            target = "Lmezz/jei/api/IModPlugin;registerRecipes(Lmezz/jei/api/registration/IRecipeRegistration;)V"))
    private static void auram$bindRecipes(IModPlugin plugin, IRecipeRegistration registration, Operation<Void> original) {
        if (!PreparedJeiPlugins.bindRecipes(plugin, registration)) original.call(plugin, registration);
    }

    @WrapOperation(method = "createRecipeManager", slice = @Slice(from = @At(value = "NEW",
            target = "mezz/jei/library/load/registration/RecipeRegistration")), at = @At(value = "INVOKE",
            target = "Lmezz/jei/library/load/PluginCaller;callOnPlugins(Ljava/lang/String;Ljava/util/List;Ljava/util/function/Consumer;)V"))
    private static void auram$registerRecipesInOrder(String title, List<IModPlugin> plugins, Consumer<IModPlugin> register,
                                                     Operation<Void> call) {
        if (!JeiStartWork.isExecuting()) {
            call.call(title, plugins, register);
            return;
        }
        for (IModPlugin plugin : plugins) {
            Runnable task = () -> call.call(title, List.of(plugin), register);
            if (plugin.getClass() == VanillaPlugin.class || AURAM_BATCHED_PLUGINS.contains(plugin.getClass().getName())) {
                JeiStartWork.enqueueBatchedRecipeRegistration(task);
            } else {
                JeiStartWork.later(task);
            }
        }
    }

    @WrapOperation(method = "createRecipeManager", at = @At(value = "INVOKE",
            target = "Lmezz/jei/library/recipes/RecipeManagerInternal;compact()V"))
    private static void auram$compactAfterRegistration(RecipeManagerInternal manager, Operation<Void> compact) {
        if (JeiStartWork.isExecuting()) JeiStartWork.later(() -> compact.call(manager));
        else compact.call(manager);
    }
}
