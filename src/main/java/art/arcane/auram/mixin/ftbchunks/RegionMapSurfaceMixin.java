package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.map.client.RegionMapSurfaceAccess;
import art.arcane.auram.map.SurfaceMapView;
import art.arcane.auram.map.SurfaceOverview;
import art.arcane.auram.map.client.FtbChunksSurface;
import art.arcane.auram.map.client.FullscreenMapZoom;
import art.arcane.auram.map.client.FullscreenMapTransform;
import art.arcane.auram.map.client.FullscreenChunkClaims;
import art.arcane.auram.map.client.MapLighting;
import art.arcane.auram.map.client.SurfaceMapClient;
import art.arcane.auram.map.client.WeatherRadar;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ftb.mods.ftbchunks.FTBChunksWorldConfig;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.gui.RegionMapPanel;
import dev.ftb.mods.ftblibrary.ui.GuiHelper;
import dev.ftb.mods.ftblibrary.ui.Panel;
import dev.ftb.mods.ftblibrary.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RegionMapPanel.class, remap = false)
abstract class RegionMapSurfaceMixin extends Panel implements RegionMapSurfaceAccess {
    @Shadow @Final private LargeMapScreen largeMap;
    @Shadow private int regionMinX;
    @Shadow private int regionMinZ;
    @Unique private static final int AURAM_REGION_WORK_PER_FRAME = 4;
    @Unique private int auram$regionWorkRemaining;
    @Unique private boolean auram$regionsChanged;
    @Unique private boolean auram$hasDrawn;
    @Unique private FullscreenMapZoom auram$zoom;
    @Unique private WeatherRadar auram$radar;

    protected RegionMapSurfaceMixin(Panel parent) {
        super(parent);
    }

    @Override
    public int auram$zoomLayoutSize() {
        return auram$zoom == null ? 0 : auram$zoom.layoutSize();
    }

    @Override
    public double auram$zoomScale() {
        return auram$zoom == null ? 1 : auram$zoom.scale();
    }

    @Override
    public void auram$zoomTo(int size, double mouseX, double mouseY, long now) {
        if (auram$zoom == null) auram$zoom = new FullscreenMapZoom(largeMap.getRegionTileSize());
        auram$zoom.retarget(size, mouseX, mouseY, now);
    }

    @Override
    public void auram$advanceZoom(long now) {
        if (auram$zoom == null) return;
        int oldLayout = auram$zoom.layoutSize();
        double x = auram$zoom.cursorX();
        double y = auram$zoom.cursorY();
        double regionX = auram$zoom.regionAt(regionMinX, getScrollX(), x);
        double regionZ = auram$zoom.regionAt(regionMinZ, getScrollY(), y);
        if (!auram$zoom.advance(now)) return;
        if (oldLayout != auram$zoom.layoutSize()) alignWidgets();
        setScrollX(auram$zoom.scrollFor(regionMinX, regionX, x));
        setScrollY(auram$zoom.scrollFor(regionMinZ, regionZ, y));
    }

    @Override
    public SurfaceMapView auram$view() {
        if (!auram$hasDrawn) {
            return null;
        }
        RegionMapPanel panel = (RegionMapPanel) (Object) this;
        var view = auram$mapTransform();
        return FtbChunksSurface.fullscreenView(largeMap.currentDimension().location(), view.minBlockX(), view.minBlockZ(),
                panel.width / view.pixelsPerBlock(), panel.height / view.pixelsPerBlock());
    }

    @Override
    public FullscreenMapTransform auram$mapTransform() {
        return FullscreenMapTransform.fromLayout(regionMinX, regionMinZ, getScrollX(), getScrollY(),
                largeMap.getRegionTileSize(), (float) auram$zoomScale());
    }

    @WrapMethod(method = "draw")
    private void auram$drawAtFractionalZoom(GuiGraphics graphics, Theme theme, int x, int y, int w, int h,
                                           Operation<Void> original) {
        float scale = (float) auram$zoomScale();
        double fractionX = auram$fraction(getScrollX());
        double fractionY = auram$fraction(getScrollY());
        if (scale == 1 && fractionX == 0 && fractionY == 0) {
            original.call(graphics, theme, x, y, w, h);
        } else {
            var pose = graphics.pose();
            pose.pushPose();
            // FTB truncates its draw offsets to integers. The pose supplies the remainder.
            pose.translate(x * (1 - scale) - fractionX * scale,
                    y * (1 - scale) - fractionY * scale, 0);
            pose.scale(scale, scale, 1);
            try {
                original.call(graphics, theme, x, y, w, h);
            } finally {
                pose.popPose();
            }
        }
        ((FullscreenChunkClaims.Access) largeMap).auram$drawClaimTiles(graphics);
    }

    @Override
    public void updateMouseOver(int x, int y) {
        if (auram$zoom == null) {
            super.updateMouseOver(x, y);
            return;
        }
        double scale = auram$zoom.scale();
        super.updateMouseOver((int) Math.floor(x / scale + auram$fraction(getScrollX())),
                (int) Math.floor(y / scale + auram$fraction(getScrollY())));
    }

    @WrapOperation(method = "draw", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbchunks/client/gui/RegionMapPanel;getScrollX()D"))
    private double auram$blockUnderMouseX(RegionMapPanel panel, Operation<Double> original) {
        return original.call(panel) + largeMap.getMouseX() * (1 / auram$zoomScale() - 1);
    }

    @WrapOperation(method = "draw", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbchunks/client/gui/RegionMapPanel;getScrollY()D"))
    private double auram$blockUnderMouseY(RegionMapPanel panel, Operation<Double> original) {
        return original.call(panel) + largeMap.getMouseY() * (1 / auram$zoomScale() - 1);
    }

    @Unique
    private static double auram$fraction(double scroll) {
        return scroll - (int) scroll;
    }

    @Override
    public boolean auram$takeRegionWork() {
        if (auram$regionWorkRemaining <= 0) return false;
        auram$regionWorkRemaining--;
        return true;
    }

    @Override
    public void auram$addedRegion() {
        auram$regionsChanged = true;
    }

    @Override
    public WeatherRadar auram$weatherRadar() {
        if (auram$radar == null) auram$radar = new WeatherRadar((RegionMapPanel) (Object) this, largeMap);
        return auram$radar;
    }

    @Inject(method = "addWidgets", at = @At(value = "FIELD",
            target = "Ldev/ftb/mods/ftbchunks/api/client/event/MapIconEvent;LARGE_MAP:Ldev/architectury/event/Event;"))
    private void auram$addWeatherBetweenTilesAndIcons(CallbackInfo ci) {
        add(auram$weatherRadar());
    }

    @Inject(method = "draw", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftblibrary/ui/Panel;draw(Lnet/minecraft/client/gui/GuiGraphics;Ldev/ftb/mods/ftblibrary/ui/Theme;IIII)V"))
    private void auram$alignWeatherRadar(GuiGraphics graphics, Theme theme, int x, int y, int w, int h,
                                        CallbackInfo ci) {
        auram$weatherRadar().align(regionMinX, regionMinZ, largeMap.getRegionTileSize());
    }

    @Inject(method = "draw", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftblibrary/ui/Panel;draw(Lnet/minecraft/client/gui/GuiGraphics;Ldev/ftb/mods/ftblibrary/ui/Theme;IIII)V"))
    private void auram$drawOverview(GuiGraphics graphics, Theme theme, int x, int y, int w, int h, CallbackInfo ci) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !FTBChunksWorldConfig.playerHasMapStage(minecraft.player)) return;
        auram$hasDrawn = true;
        var view = auram$view();
        int size = largeMap.getRegionTileSize();
        double pixelsPerBlock = size / 512D;
        var window = minecraft.getWindow();
        double screenPixelsPerBlock = pixelsPerBlock * auram$zoomScale() * window.getGuiScale();
        int level = SurfaceOverview.level(screenPixelsPerBlock);
        GuiHelper.pushScissor(window, x, y, w, h);
        try {
            SurfaceMapClient.drawOverview(graphics, view, level, pixelsPerBlock,
                    x - (int) getScrollX() - (double) regionMinX * size,
                    y - (int) getScrollY() - (double) regionMinZ * size,
                    MapLighting.fullscreenShade(largeMap.currentDimension()));
        } finally {
            GuiHelper.popScissor(window);
        }
    }

    @Inject(method = "draw", at = @At("HEAD"))
    private void auram$showNewRegions(GuiGraphics graphics, Theme theme, int x, int y, int w, int h, CallbackInfo ci) {
        auram$regionWorkRemaining = AURAM_REGION_WORK_PER_FRAME;
        if (!auram$regionsChanged) {
            return;
        }
        auram$regionsChanged = false;
        RegionMapPanel panel = (RegionMapPanel) (Object) this;
        int size = largeMap.getRegionTileSize();
        double centerX = regionMinX + (panel.getScrollX() + panel.width / 2.0) / size;
        double centerZ = regionMinZ + (panel.getScrollY() + panel.height / 2.0) / size;
        panel.refreshWidgets();
        panel.scrollTo(centerX, centerZ);
    }

    @Inject(method = "draw", at = @At("TAIL"))
    private void auram$recordInitialLayout(GuiGraphics graphics, Theme theme, int x, int y, int w, int h,
                                           CallbackInfo ci) {
        auram$hasDrawn = true;
    }
}
