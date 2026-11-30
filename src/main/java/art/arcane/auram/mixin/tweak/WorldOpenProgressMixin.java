package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.launch.ClientLoadingProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(WorldOpenFlows.class)
abstract class WorldOpenProgressMixin {
    @Inject(method = "doLoadLevel", at = @At("HEAD"), remap = false)
    private void auram$startWorldLoad(CallbackInfo ci) {
        ClientLoadingProgress.loadWorld();
    }

    @WrapOperation(method = "loadWorldDataBlocking", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;managedBlock(Ljava/util/function/BooleanSupplier;)V"))
    private void auram$refreshWhileAwaitingDatapacks(Minecraft client, BooleanSupplier ready,
                                                    Operation<Void> original) {
        original.call(client, (BooleanSupplier) () -> {
            if (ready.getAsBoolean()) return true;
            ClientLoadingProgress.refreshWhileLoading();
            return false;
        });
    }

    @Inject(method = {"createFreshLevel", "createLevelFromExistingSettings"}, at = @At("HEAD"))
    private void auram$startWorldCreation(CallbackInfo ci) {
        ClientLoadingProgress.createWorld();
    }
}
