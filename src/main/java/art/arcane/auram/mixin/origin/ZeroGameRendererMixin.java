package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.ZeroDimension;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
abstract class ZeroGameRendererMixin {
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
}
