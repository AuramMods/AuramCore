package art.arcane.auram.mixin.impact;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class PlayerHurtCameraMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "bobHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getHurtDir()F"), cancellable = true)
    private void auram$skipPlayerDamageTilt(PoseStack pose, float partialTick, CallbackInfo ci) {
        if (minecraft.getCameraEntity() instanceof Player) ci.cancel();
    }
}
