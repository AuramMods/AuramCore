package art.arcane.auram.mixin.menu;

import art.arcane.auram.client.menu.AuramMenu;
import art.arcane.auram.origin.ZeroDimension;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class MenuGameRendererMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;pauseGame(Z)V"))
    private void auram$pauseOnFocusLoss(Minecraft client, boolean pauseOnly, Operation<Void> pause) {
        if (!ZeroDimension.contains(client.level)) pause.call(client, pauseOnly);
    }

    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/Camera;setup(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/world/entity/Entity;ZZF)V"))
    private void auram$holdOriginCamera(Camera camera, BlockGetter level, Entity entity, boolean detached,
                                        boolean mirrored, float partialTick, Operation<Void> setup) {
        var client = Minecraft.getInstance();
        if (client.player != null && ZeroDimension.contains(client.level)) {
            ZeroDimension.lockPose(client.player);
            setup.call(camera, level, client.player, false, false, partialTick);
        } else {
            setup.call(camera, level, entity, detached, mirrored, partialTick);
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/toasts/ToastComponent;render(Lnet/minecraft/client/gui/GuiGraphics;)V"))
    private void auram$drawClosingMenu(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci,
                                       @Local GuiGraphics graphics) {
        AuramMenu.drawClosing(graphics);
    }
}
