package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.Auram;
import art.arcane.auram.client.MinimapFeather;
import art.arcane.auram.client.MinimapTerrainUpload;
import art.arcane.auram.client.MinimapZoom;
import art.arcane.auram.map.client.MapLighting;
import art.arcane.auram.weather.client.WeatherRadarTexture;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientConfig;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FTBChunksClient.class, remap = false)
abstract class MinimapOverlayMixin {
    @Unique
    private static final ResourceLocation AURAM$PLAYER_DOT =
            new ResourceLocation(Auram.MODID, "textures/gui/minimap_player_dot.png");

    @Inject(method = "generateTextureId", at = @At("RETURN"))
    private void auram$clampMapTextureEdges(int width, int height, CallbackInfoReturnable<Integer> result) {
        // TextureUtil.prepareImage leaves the new map texture bound. Limit linear sampling to its own edges.
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    @WrapOperation(method = "renderHud", slice = @Slice(
            from = @At(value = "FIELD", target = "Ldev/ftb/mods/ftbchunks/client/FTBChunksClient;CIRCLE_MASK:Lnet/minecraft/resources/ResourceLocation;"),
            to = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(II)V")),
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/Tesselator;end()V", remap = true))
    private void auram$skipCircularDepthMask(Tesselator tessellator, Operation<Void> draw) {
        auram$skipCircularBatch(tessellator, draw);
    }

    @WrapOperation(method = "renderHud", slice = @Slice(
            from = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(II)V"),
            to = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;disableDepthTest()V")),
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/Tesselator;end()V", remap = true))
    private void auram$drawRadarWithTerrain(Tesselator tessellator, Operation<Void> draw,
                                            @Local(name = "offX") float centerU,
                                            @Local(name = "offZ") float centerV,
                                            @Local(name = "zws") float uvRadius,
                                            @Local(name = "playerX") double playerX,
                                            @Local(name = "playerZ") double playerZ,
                                            @Local(name = "zoom0") float zoom,
                                            @Local(name = "minimapBlur") boolean blur,
                                            @Local(name = "size") int size,
                                            @Local(name = "guiScale") double guiScale) {
        int filter = MinimapZoom.blurTerrain(blur, size, guiScale, zoom) ? GL11.GL_LINEAR : GL11.GL_NEAREST;
        RenderSystem.bindTextureForSetup(RenderSystem.getShaderTexture(0));
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        boolean circular = auram$useFeather();
        var radar = MinimapFeather.isLoaded() ? WeatherRadarTexture.snapshot() : null;
        if (MinimapFeather.isLoaded()) {
            // The terrain quad's UVs already carry its moving center and zoom. The shader clips
            // the circle itself, so this draw does not need FTB's depth-only hard mask.
            if (circular) RenderSystem.disableDepthTest();
            // Other HUD draws can change blending without invalidating the cached shader blend mode.
            RenderSystem.enableBlend();
            RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
            RenderSystem.defaultBlendFunc();
            MinimapFeather.use(centerU, centerV, uvRadius, circular, MapLighting.minimapBrightness());
        }
        if (radar == null) {
            MinimapTerrainUpload.draw(() -> draw.call(tessellator));
            return;
        }
        int previousTexture = RenderSystem.getShaderTexture(1);
        MinimapFeather.setRadarBounds(radar, playerX, playerZ, zoom);
        RenderSystem.setShaderTexture(1, WeatherRadarTexture.textureId());
        try {
            MinimapTerrainUpload.draw(() -> draw.call(tessellator));
        } finally {
            RenderSystem.setShaderTexture(1, previousTexture);
        }
    }

    @WrapOperation(method = "renderHud", slice = @Slice(
            from = @At(value = "FIELD", target = "Ldev/ftb/mods/ftbchunks/client/FTBChunksClient;CIRCLE_BORDER:Lnet/minecraft/resources/ResourceLocation;"),
            to = @At(value = "FIELD", target = "Lcom/mojang/blaze3d/vertex/VertexFormat$Mode;DEBUG_LINES:Lcom/mojang/blaze3d/vertex/VertexFormat$Mode;")),
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/Tesselator;end()V", remap = true))
    private void auram$skipCircularBorder(Tesselator tessellator, Operation<Void> draw) {
        auram$skipCircularBatch(tessellator, draw);
    }

    @Unique
    private static boolean auram$useFeather() {
        return !FTBChunksClientConfig.SQUARE_MINIMAP.get() && MinimapFeather.isLoaded();
    }

    @Unique
    private static void auram$skipCircularBatch(Tesselator tessellator, Operation<Void> draw) {
        if (auram$useFeather()) {
            tessellator.getBuilder().end().release();
        } else {
            draw.call(tessellator);
        }
    }

    @WrapOperation(method = "renderHud", slice = @Slice(
            from = @At(value = "FIELD", target = "Lcom/mojang/blaze3d/vertex/VertexFormat$Mode;DEBUG_LINES:Lcom/mojang/blaze3d/vertex/VertexFormat$Mode;", remap = false),
            to = @At(value = "FIELD", target = "Ldev/ftb/mods/ftbchunks/client/FTBChunksClientConfig;MINIMAP_COMPASS:Ldev/ftb/mods/ftblibrary/snbt/config/BooleanValue;", remap = false)),
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/Tesselator;end()V", remap = true))
    private void auram$discardCompassReticle(Tesselator tessellator, Operation<Void> draw) {
        // Release the reticle batch without uploading it so the next minimap draw can reuse the builder.
        tessellator.getBuilder().end().release();
    }

    @ModifyExpressionValue(method = "renderHud", at = @At(value = "FIELD", target =
            "Ldev/ftb/mods/ftbchunks/client/FTBChunksClient;PLAYER:Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation auram$replaceMinimapPlayerTexture(ResourceLocation original) {
        return AURAM$PLAYER_DOT;
    }
}
