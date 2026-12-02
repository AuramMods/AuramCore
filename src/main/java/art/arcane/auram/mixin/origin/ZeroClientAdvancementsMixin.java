package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.ZeroDimension;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.advancements.Advancement;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.telemetry.WorldSessionTelemetryManager;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientAdvancements.class)
abstract class ZeroClientAdvancementsMixin {
    @WrapWithCondition(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/toasts/ToastComponent;addToast(Lnet/minecraft/client/gui/components/toasts/Toast;)V"))
    private boolean auram$skipAdvancementToastInZero(ToastComponent toasts, Toast toast) {
        return !ZeroDimension.contains(toasts.getMinecraft().level);
    }

    @WrapWithCondition(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/telemetry/WorldSessionTelemetryManager;onAdvancementDone(Lnet/minecraft/world/level/Level;Lnet/minecraft/advancements/Advancement;)V"))
    private boolean auram$skipAdvancementTelemetryInZero(WorldSessionTelemetryManager telemetry,
                                                        Level level, Advancement advancement) {
        return !ZeroDimension.contains(level);
    }
}
