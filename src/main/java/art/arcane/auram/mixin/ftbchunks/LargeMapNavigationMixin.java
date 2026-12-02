package art.arcane.auram.mixin.ftbchunks;

import art.arcane.auram.client.menu.AuramMenu;
import art.arcane.auram.map.client.FullscreenChunkClaims;
import art.arcane.auram.map.client.FullscreenMapFling;
import art.arcane.auram.map.client.RegionMapSurfaceAccess;
import art.arcane.auram.weather.WeatherRadarLayer;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ftb.mods.ftbchunks.client.FTBChunksClient;
import dev.ftb.mods.ftbchunks.client.gui.LargeMapScreen;
import dev.ftb.mods.ftbchunks.client.gui.RegionMapPanel;
import dev.ftb.mods.ftbchunks.client.map.MapDimension;
import dev.ftb.mods.ftblibrary.ui.BaseScreen;
import dev.ftb.mods.ftblibrary.ui.Button;
import dev.ftb.mods.ftblibrary.ui.Theme;
import dev.ftb.mods.ftblibrary.ui.input.Key;
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.level.ChunkPos;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LargeMapScreen.class, remap = false)
abstract class LargeMapNavigationMixin extends BaseScreen implements FullscreenChunkClaims.Access {
    @Shadow @Final private RegionMapPanel regionPanel;
    @Shadow private int zoom;
    @Shadow private int minZoom;
    @Shadow int grabbed;
    @Shadow int scrollWidth;
    @Shadow int scrollHeight;
    @Shadow private boolean movedToPlayer;
    @Shadow private Button claimChunksButton;
    @Shadow private Button waypointManagerButton;
    @Shadow private Button infoButton;
    @Shadow private Button infoSortScreen;
    @Shadow private Button clearDeathpointsButton;
    @Shadow MapDimension dimension;

    @Unique private final FullscreenMapFling auram$fling = new FullscreenMapFling();
    @Unique private boolean auram$seededView;
    @Unique private int auram$maximumZoom = 1024;
    @Unique private Button[] auram$radarButtons;
    @Unique private final FullscreenChunkClaims auram$claims = new FullscreenChunkClaims();

    @Override
    public FullscreenChunkClaims auram$chunkClaims() {
        return auram$claims;
    }

    @Override
    public void auram$toggleChunkClaims() {
        auram$stopPanning();
        closeContextMenu();
        auram$claims.setActive(!auram$claims.active());
    }

    @Override
    public boolean auram$exitChunkClaims() {
        if (!auram$claims.active()) return false;
        auram$claims.setActive(false);
        auram$stopPanning();
        return true;
    }

    @Inject(method = "drawDefaultBackground", at = @At("HEAD"))
    private void auram$useMenuView(GuiGraphics graphics, CallbackInfoReturnable<Boolean> result) {
        if (auram$seededView) return;
        auram$seededView = true;
        var view = AuramMenu.mapView();
        if (view == null || !view.dimension().equals(dimension.dimension)) return;
        zoom = view.zoom();
        auram$maximumZoom = Math.max(auram$maximumZoom, zoom);
        regionPanel.resetScroll();
        regionPanel.scrollTo(view.x() / 512.0, view.z() / 512.0);
        movedToPlayer = true;
    }

    @Inject(method = "addZoom", at = @At("HEAD"), cancellable = true)
    private void auram$zoomAroundCursor(double wheel, CallbackInfo ci) {
        ci.cancel();
        if (wheel == 0) return;
        auram$stopPanning();
        int target = Math.max(minZoom, Math.min(auram$maximumZoom, wheel > 0 ? zoom * 2 : zoom / 2));
        if (target == zoom) return;
        auram$mapSurface().auram$zoomTo(target * 2, auram$mouseX(), auram$mouseY(), System.nanoTime());
        zoom = target;
    }

    @Inject(method = "getRegionTileSize", at = @At("HEAD"), cancellable = true)
    private void auram$useAnimatedTileSize(CallbackInfoReturnable<Integer> cir) {
        if (regionPanel == null) return;
        int size = auram$mapSurface().auram$zoomLayoutSize();
        if (size > 0) cir.setReturnValue(size);
    }

    @Inject(method = "drawBackground", at = @At("HEAD"))
    private void auram$animateMap(GuiGraphics graphics, Theme theme, int x, int y, int width, int height,
                                  CallbackInfo ci) {
        long now = System.nanoTime();
        var surface = auram$mapSurface();
        surface.auram$advanceZoom(now);
        float scale = (float) surface.auram$zoomScale();
        var offset = auram$fling.advance(now);
        if (offset.x() != 0 || offset.y() != 0) {
            auram$pan(offset.x() / scale, offset.y() / scale);
        }
    }

    @Inject(method = "drawBackground", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbchunks/client/gui/LargeMapScreen;getRegionTileSize()I"), cancellable = true)
    private void auram$hideRegionGrid(GuiGraphics graphics, Theme theme, int x, int y, int width, int height,
                                      CallbackInfo ci) {
        // The rest of FTB's background draw only paints the region grid.
        ci.cancel();
    }

    @WrapMethod(method = "mousePressed")
    private boolean auram$beginDrag(MouseButton button, Operation<Boolean> original) {
        auram$stopPanning();
        if (auram$claims.active() && (button.isLeft() || button.isRight())) {
            double x = auram$mouseX();
            double y = auram$mouseY();
            if (!anyModalPanelOpen() && auram$claims.overStatus(x, y, width, AuramMenu.BAR_HEIGHT)) return true;
            ChunkPos chunk = auram$claimUnderMouse(x, y);
            if (chunk != null) {
                boolean shift = Screen.hasShiftDown();
                auram$claims.startClick(dimension.dimension, chunk, x, y, button.id, shift);
                if (button.isLeft() && !shift) {
                    grabbed = 1;
                    auram$fling.begin(System.nanoTime());
                }
                return true;
            }
        }
        boolean handled = original.call(button);
        if (!handled && button.isMiddle() && !anyModalPanelOpen() && regionPanel.isMouseOver()) {
            var surface = auram$mapSurface();
            if (surface.auram$zoomLayoutSize() > 0) {
                surface.auram$zoomTo(zoom * 2, regionPanel.width * 0.5, regionPanel.height * 0.5, System.nanoTime());
            }
            movedToPlayer = false;
            return true;
        }
        if (button.isLeft() && grabbed != 0) {
            auram$fling.begin(System.nanoTime());
        }
        return handled;
    }

    @Override
    public boolean mouseDragged(int button, double dx, double dy) {
        if (auram$claims.active() && auram$claims.stillClicking(button, auram$mouseX(), auram$mouseY())) return true;
        if (button != MouseButton.LEFT.id || grabbed == 0) {
            return super.mouseDragged(button, dx, dy);
        }

        double scale = auram$mapSurface().auram$zoomScale();
        double beforeX = regionPanel.getScrollX();
        double beforeY = regionPanel.getScrollY();
        auram$pan(-dx / scale, -dy / scale);
        auram$fling.drag(System.nanoTime(),
                (regionPanel.getScrollX() - beforeX) * scale,
                (regionPanel.getScrollY() - beforeY) * scale);
        return true;
    }

    @Override
    public void mouseReleased(MouseButton button) {
        if (auram$claims.active() && (button.isLeft() || button.isRight())) {
            double x = auram$mouseX();
            double y = auram$mouseY();
            auram$claims.release(dimension.dimension, auram$claimUnderMouse(x, y), x, y, button.id, button.isLeft());
        }
        if (button.isLeft() && grabbed != 0) auram$fling.release(System.nanoTime());
        super.mouseReleased(button);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void auram$claimModeShortcuts(Key key, CallbackInfoReturnable<Boolean> result) {
        if (anyModalPanelOpen()) return;
        if (key.esc() && auram$exitChunkClaims()) {
            result.setReturnValue(true);
        } else if (FTBChunksClient.doesKeybindMatch(FTBChunksClient.INSTANCE.openClaimManagerKey, key)) {
            auram$toggleChunkClaims();
            result.setReturnValue(true);
        }
    }

    @Inject(method = "drawForeground", at = @At("TAIL"))
    private void auram$drawClaimMode(GuiGraphics graphics, Theme theme, int x, int y, int w, int h, CallbackInfo ci) {
        if (!auram$claims.active() || anyModalPanelOpen()) return;
        auram$claims.drawStatus(graphics, dimension.dimension, w, AuramMenu.BAR_HEIGHT);
    }

    @Override
    public void auram$drawClaimTiles(GuiGraphics graphics) {
        if (!auram$claims.active()) return;
        var transform = auram$mapSurface().auram$mapTransform();
        var hovered = grabbed == 0 ? auram$claimUnderMouse(auram$mouseX(), auram$mouseY()) : null;
        graphics.enableScissor(0, AuramMenu.BAR_HEIGHT, width, height);
        try {
            graphics.drawManaged(() -> auram$claims.drawChunks(graphics, dimension.dimension, transform,
                    width, height, AuramMenu.BAR_HEIGHT, hovered));
        } finally {
            graphics.disableScissor();
        }
    }

    @Unique
    private ChunkPos auram$claimUnderMouse(double x, double y) {
        if (anyModalPanelOpen() || x < 0 || x >= regionPanel.width || y < AuramMenu.BAR_HEIGHT || y >= regionPanel.height
                || auram$claims.overStatus(x, y, width, AuramMenu.BAR_HEIGHT)) return null;
        for (var widget : getWidgets()) {
            if (widget != regionPanel && widget.shouldDraw() && widget.isMouseOver()) return null;
        }
        return auram$mapSurface().auram$mapTransform().chunkAt(x, y);
    }

    @Unique
    private double auram$mouseX() {
        var client = Minecraft.getInstance();
        var window = client.getWindow();
        return client.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
    }

    @Unique
    private double auram$mouseY() {
        var client = Minecraft.getInstance();
        var window = client.getWindow();
        return client.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
    }

    @ModifyExpressionValue(method = "drawBackground", at = @At(value = "FIELD",
            target = "Ldev/ftb/mods/ftbchunks/client/gui/LargeMapScreen;grabbed:I", opcode = Opcodes.GETFIELD))
    private int auram$panOnInputEvents(int grabbed) {
        // Pointer events already moved the map, including motion between two renders.
        return 0;
    }

    @Inject(method = "keyPressed", at = @At(value = "FIELD",
            target = "Ldev/ftb/mods/ftbchunks/client/gui/LargeMapScreen;movedToPlayer:Z", opcode = Opcodes.PUTFIELD))
    private void auram$recenterWithoutMomentum(Key key, CallbackInfoReturnable<Boolean> result) {
        auram$stopPanning();
    }

    @Inject(method = "keyPressed", at = @At(value = "FIELD", target =
            "Ldev/ftb/mods/ftbchunks/client/FTBChunksClientConfig;CHUNK_GRID:Ldev/ftb/mods/ftblibrary/snbt/config/BooleanValue;"),
            cancellable = true)
    private void auram$consumeChunkGridShortcut(Key key, CallbackInfoReturnable<Boolean> result) {
        result.setReturnValue(true);
    }

    @Inject(method = "onInit", at = @At("HEAD"))
    private void auram$resetDragOnInit(CallbackInfoReturnable<Boolean> result) {
        auram$stopPanning();
    }

    @Inject(method = "onClosed", at = @At("HEAD"))
    private void auram$resetDragOnClose(CallbackInfo ci) {
        auram$claims.setActive(false);
        auram$stopPanning();
    }

    @Unique
    private void auram$stopPanning() {
        grabbed = 0;
        auram$fling.stop();
    }

    @Unique
    private void auram$pan(double dx, double dy) {
        int maxX = scrollWidth - regionPanel.width;
        int maxY = scrollHeight - regionPanel.height;
        if (maxX > 0) regionPanel.setScrollX(Math.max(0, Math.min(maxX, regionPanel.getScrollX() + dx)));
        if (maxY > 0) regionPanel.setScrollY(Math.max(0, Math.min(maxY, regionPanel.getScrollY() + dy)));
    }

    @WrapOperation(method = "drawBackground", at = @At(value = "INVOKE", ordinal = 1,
            target = "Ldev/ftb/mods/ftbchunks/client/gui/RegionMapPanel;setScrollX(D)V"))
    private void auram$keepHorizontalZoomAnchor(RegionMapPanel panel, double scroll, Operation<Void> original) {
        if (auram$mapSurface().auram$zoomLayoutSize() == 0) original.call(panel, scroll);
    }

    @WrapOperation(method = "drawBackground", at = @At(value = "INVOKE", ordinal = 1,
            target = "Ldev/ftb/mods/ftbchunks/client/gui/RegionMapPanel;setScrollY(D)V"))
    private void auram$keepVerticalZoomAnchor(RegionMapPanel panel, double scroll, Operation<Void> original) {
        if (auram$mapSurface().auram$zoomLayoutSize() == 0) original.call(panel, scroll);
    }

    @Unique
    private RegionMapSurfaceAccess auram$mapSurface() {
        return (RegionMapSurfaceAccess) regionPanel;
    }

    @Inject(method = "addWidgets", at = @At("RETURN"))
    private void auram$addRadarButtons(CallbackInfo ci) {
        var radar = auram$mapSurface().auram$weatherRadar();
        var layers = WeatherRadarLayer.values();
        auram$radarButtons = new Button[layers.length - 1];
        int index = 0;
        for (var layer : layers) {
            if (layer == WeatherRadarLayer.OFF) continue;
            Button button = radar.button(layer);
            auram$radarButtons[index++] = button;
            add(button);
        }
    }

    @Inject(method = "alignWidgets", at = @At("RETURN"))
    private void auram$placeMapToolsBelowHeader(CallbackInfo ci) {
        auram$shift(claimChunksButton);
        auram$shift(waypointManagerButton);
        auram$shift(infoButton);
        auram$shift(infoSortScreen);
        auram$shift(clearDeathpointsButton);
        if (auram$radarButtons != null) {
            for (int i = 0; i < auram$radarButtons.length; i++) {
                auram$radarButtons[i].setPosAndSize(width - 20, AuramMenu.BAR_HEIGHT + 2 + i * 20, 18, 18);
            }
        }
    }

    @Unique
    private void auram$shift(Button button) {
        button.setY(button.getPosY() + AuramMenu.BAR_HEIGHT);
    }
}
