package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import art.arcane.auram.client.jei.JeiGuiIngredients;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.forge.events.RuntimeEventSubscriptions;
import mezz.jei.api.registration.IRuntimeRegistration;
import mezz.jei.gui.startup.JeiEventHandlers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "mezz.jei.forge.plugins.forge.ForgeGuiPlugin", remap = false)
abstract class DeferredJeiGuiEventsMixin {
    @WrapMethod(method = "registerRuntime")
    private void auram$prepareListBeforeBuildingOverlay(IRuntimeRegistration registration, Operation<Void> original) {
        if (!JeiStartWork.isExecuting()) {
            original.call(registration);
            return;
        }
        var list = JeiGuiIngredients.prepare(registration.getIngredientManager(),
                registration.getJeiHelpers().getModIdHelper());
        JeiStartWork.later(() -> JeiGuiIngredients.withPrepared(list, () -> original.call(registration)));
    }

    @WrapOperation(method = "registerRuntime", at = @At(value = "INVOKE",
            target = "Lmezz/jei/forge/startup/EventRegistration;registerEvents(Lmezz/jei/forge/events/RuntimeEventSubscriptions;"
                    + "Lmezz/jei/gui/startup/JeiEventHandlers;)V"))
    private void auram$waitForRuntimePublication(RuntimeEventSubscriptions subscriptions, JeiEventHandlers handlers,
                                             Operation<Void> subscribe) {
        if (JeiStartWork.isExecuting()) JeiStartWork.beforeRuntimePublication(() -> subscribe.call(subscriptions, handlers));
        else subscribe.call(subscriptions, handlers);
    }
}
