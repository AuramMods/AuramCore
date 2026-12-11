package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.DimensionMapPolicy;
import art.arcane.auram.client.CompassHeading;
import art.arcane.auram.waystone.MinimapDestinations;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.ref.WeakReference;

@Mixin(value = FTBChunksClient.class, remap = false)
abstract class MinimapWidgetMixin {
    @Unique private final CompassHeading auram$heading = new CompassHeading();
    @Unique private WeakReference<ClientLevel> auram$level = new WeakReference<>(null);

    @WrapMethod(method = "renderHud")
    private void auram$renderHud(GuiGraphics graphics, float tickDelta, Operation<Void> render) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != auram$level.get()) {
            auram$level = new WeakReference<>(level);
            auram$heading.reset();
        }
        if (DimensionMapPolicy.blocked(level)) return;
        render.call(graphics, tickDelta);
    }

    @ModifyExpressionValue(method = "renderHud", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getYRot()F", remap = true))
    private float auram$smoothHeading(float yaw) {
        return auram$heading.update(System.nanoTime(), yaw);
    }

    @Inject(method = "renderHud", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/Tesselator;getInstance()Lcom/mojang/blaze3d/vertex/Tesselator;",
            remap = true))
    private void auram$beginWidget(GuiGraphics graphics, float tickDelta, CallbackInfo ci,
                                   @Local(name = "rotationLocked") boolean rotationLocked) {
        if (rotationLocked) auram$heading.reset();
        // Terrain stays in FTB's minimap texture. Positions and icons are resolved for this frame.
        MinimapDestinations.beginFrame();
    }
}
