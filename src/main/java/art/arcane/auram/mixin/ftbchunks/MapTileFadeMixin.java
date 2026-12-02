package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.client.MapLighting;
import art.arcane.auram.map.client.MapRegionSurfaceAccess;
import art.arcane.auram.map.client.RegionMapSurfaceAccess;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.ftb.mods.ftbchunks.client.gui.MapTileWidget;
import dev.ftb.mods.ftbchunks.client.map.MapRegion;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.ui.Theme;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MapTileWidget.class, remap = false)
abstract class MapTileFadeMixin {
    @Shadow @Final public MapRegion region;

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void auram$skipEmptyStreamRegion(GuiGraphics graphics, Theme theme, int x, int y, int w, int h,
                                             CallbackInfo ci) {
        var surface = (MapRegionSurfaceAccess) region;
        if (surface.auram$isStreamOnly() && surface.auram$tiles() == null) ci.cancel();
    }

    @WrapOperation(method = "draw", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbchunks/client/map/MapRegion;getRenderedMapImageTextureId()I"))
    private int auram$drawAvailableTexture(MapRegion region, Operation<Integer> original) {
        var parent = ((MapTileWidget) (Object) this).getParent();
        if (parent instanceof RegionMapSurfaceAccess map) {
            return ((MapRegionSurfaceAccess) region).auram$fullscreenTexture(map);
        }
        return original.call(region);
    }

    @WrapOperation(method = "draw", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftblibrary/ui/GuiHelper;drawTexturedRect(Lnet/minecraft/client/gui/GuiGraphics;IIIILdev/ftb/mods/ftblibrary/icon/Color4I;FFFF)V"))
    private void auram$fadeNewTiles(GuiGraphics graphics, int x, int y, int width, int height, Color4I color,
                                    float u0, float v0, float u1, float v1, Operation<Void> original) {
        var surface = (MapRegionSurfaceAccess) region;
        int shade = MapLighting.fullscreenShade(region.dimension.dimension);
        if (!surface.auram$drawChunkFade(graphics, x, y, width, height, shade)) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            var tint = shade == 255 ? color : Color4I.rgba(
                    (color.redi() * shade + 127) / 255,
                    (color.greeni() * shade + 127) / 255,
                    (color.bluei() * shade + 127) / 255, color.alphai());
            original.call(graphics, x, y, width, height, tint, u0, v0, u1, v1);
        }
    }
}
