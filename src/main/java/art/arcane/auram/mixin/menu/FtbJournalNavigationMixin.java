package art.arcane.auram.mixin.menu;

import art.arcane.auram.client.menu.JournalCamera;
import art.arcane.auram.map.client.FullscreenMapFling;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ftb.mods.ftblibrary.ui.BaseScreen;
import dev.ftb.mods.ftblibrary.ui.input.Key;
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestButton;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestPanel;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen;
import dev.ftb.mods.ftbquests.quest.BaseQuestFile;
import dev.ftb.mods.ftbquests.quest.Chapter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.WeakHashMap;

@Mixin(value = QuestScreen.class, remap = false)
abstract class FtbJournalNavigationMixin extends BaseScreen {
    @Shadow @Final public QuestPanel questPanel;
    @Shadow Chapter selectedChapter;
    @Shadow MouseButton grabbed;
    @Shadow int zoom;
    @Shadow boolean movingObjects;

    // FTB owns the lifetime of each saved view, including replacing it when the quest file changes.
    @Unique private static final Map<QuestScreen.PersistedData, JournalCamera.View> auram$savedViews = new WeakHashMap<>();
    @Unique private final FullscreenMapFling auram$fling = new FullscreenMapFling();
    @Unique private JournalCamera.Transition auram$camera;
    @Unique private JournalCamera.View auram$pendingView;
    @Unique private double auram$displayZoom;
    @Unique private boolean auram$fitPending;

    @Inject(method = "addZoom", at = @At("HEAD"), cancellable = true)
    private void auram$zoomAroundCursor(double wheel, CallbackInfo ci) {
        ci.cancel();
        if (wheel == 0 || selectedChapter == null) return;
        auram$fling.stop();
        grabbed = null;

        long now = System.nanoTime();
        auram$advanceCamera(now);
        var view = auram$currentView();
        double targetZoom = auram$camera == null ? view.zoom() : auram$camera.target().zoom();
        var client = Minecraft.getInstance();
        var window = client.getWindow();
        double mouseX = client.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
        double mouseY = client.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
        var target = view.wheel(targetZoom, wheel, mouseX - questPanel.getX(), mouseY - questPanel.getY());
        if (target.zoom() != targetZoom) auram$camera = new JournalCamera.Transition(view, target, now);
    }

    @Inject(method = {"getQuestButtonSize", "getQuestButtonSpacing"}, at = @At("RETURN"), cancellable = true)
    private void auram$useFractionalZoom(CallbackInfoReturnable<Double> result) {
        if (auram$displayZoom > 0) result.setReturnValue(result.getReturnValueD() * auram$displayZoom / zoom);
    }

    @Unique
    private JournalCamera.View auram$currentView() {
        return new JournalCamera.View(auram$displayZoom > 0 ? auram$displayZoom : zoom,
                questPanel.getScrollX(), questPanel.getScrollY());
    }

    @Unique
    private void auram$applyView(JournalCamera.View view) {
        if (view.zoom() != (auram$displayZoom > 0 ? auram$displayZoom : zoom)) {
            auram$displayZoom = view.zoom();
            zoom = (int) Math.round(view.zoom());
            questPanel.alignWidgets();
        }
        questPanel.setScrollX(view.scrollX());
        questPanel.setScrollY(view.scrollY());
    }

    @Unique
    private void auram$advanceCamera(long now) {
        if (auram$camera == null) return;
        var view = auram$camera.at(now);
        auram$applyView(view);
        if (view == auram$camera.target()) auram$camera = null;
    }

    @Unique
    private void auram$fitVisibleQuests(long now) {
        double left = Double.POSITIVE_INFINITY;
        double top = Double.POSITIVE_INFINITY;
        double right = Double.NEGATIVE_INFINITY;
        double bottom = Double.NEGATIVE_INFINITY;
        for (var widget : questPanel.getWidgets()) {
            if (!(widget instanceof QuestButton button) || !button.shouldDraw()) continue;
            left = Math.min(left, button.getPosX());
            top = Math.min(top, button.getPosY());
            right = Math.max(right, button.getPosX() + Math.max(1, button.width));
            bottom = Math.max(bottom, button.getPosY() + Math.max(1, button.height));
        }
        if (!Double.isFinite(left)) return;

        auram$stopMotion();
        var current = auram$currentView();
        var target = new JournalCamera.Bounds(left, top, right, bottom)
                .fit(current.zoom(), questPanel.width, questPanel.height);
        auram$camera = new JournalCamera.Transition(current, target, now);
    }

    @Override
    public void updateMouseOver(int mouseX, int mouseY) {
        if (selectedChapter != null && questPanel.width > 0 && questPanel.height > 0) {
            long now = System.nanoTime();
            if (auram$pendingView != null) {
                auram$applyView(auram$pendingView.offset(-questPanel.width / 2.0, -questPanel.height / 2.0));
                auram$pendingView = null;
            }
            if (auram$fitPending) {
                auram$fitPending = false;
                auram$fitVisibleQuests(now);
            }
            // Fit and wheel motion use the same camera, before FTB computes hover and hitboxes.
            auram$advanceCamera(now);
            var offset = auram$fling.advance(now);
            if (offset.x() != 0 || offset.y() != 0) {
                questPanel.setScrollX(questPanel.getScrollX() + offset.x());
                questPanel.setScrollY(questPanel.getScrollY() + offset.y());
            }
        }
        super.updateMouseOver(mouseX, mouseY);
    }

    @Override
    public boolean mousePressed(MouseButton button) {
        auram$fling.stop();
        if (button.isMiddle() && !Screen.hasShiftDown() && !movingObjects && selectedChapter != null
                && !anyModalPanelOpen() && questPanel.isMouseOver()) {
            auram$fitPending = false;
            auram$fitVisibleQuests(System.nanoTime());
            return true;
        }
        boolean handled = super.mousePressed(button);
        if (handled && button.isLeft() && grabbed == button) {
            auram$camera = null;
            auram$fling.begin(System.nanoTime());
        }
        return handled;
    }

    @Override
    public boolean mouseDragged(int button, double dx, double dy) {
        if (button != MouseButton.LEFT.id || grabbed != MouseButton.LEFT || anyModalPanelOpen()) {
            return super.mouseDragged(button, dx, dy);
        }
        double beforeX = questPanel.getScrollX();
        double beforeY = questPanel.getScrollY();
        questPanel.setScrollX(beforeX - dx);
        questPanel.setScrollY(beforeY - dy);
        auram$fling.drag(System.nanoTime(), -dx, -dy);
        return true;
    }

    @Override
    public void mouseReleased(MouseButton button) {
        if (button.isLeft() && grabbed == button) auram$fling.release(System.nanoTime());
        super.mouseReleased(button);
    }

    @ModifyExpressionValue(method = "drawBackground", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftblibrary/ui/input/MouseButton;isLeft()Z"))
    private boolean auram$panOnInputEvents(boolean left) {
        // Shift-middle editor selection still uses the native render path.
        return false;
    }

    @Inject(method = "selectChapter", at = @At("HEAD"))
    private void auram$stopForChapterChange(Chapter chapter, CallbackInfo ci) {
        if (chapter == selectedChapter) return;
        auram$stopMotion();
        auram$pendingView = null;
        auram$fitPending = chapter != null;
    }

    @Inject(method = {"scrollTo", "onClosed"}, at = @At("HEAD"))
    private void auram$stopForViewChange(CallbackInfo ci) {
        auram$stopMotion();
    }

    @Inject(method = "restorePersistedScreenData", at = @At("HEAD"))
    private void auram$restoreNativeZoom(CallbackInfo ci) {
        auram$stopMotion();
        auram$displayZoom = 0;
    }

    @Inject(method = "restorePersistedScreenData", at = @At("RETURN"))
    private void auram$restoreSavedView(BaseQuestFile file, QuestScreen.PersistedData data, CallbackInfo ci) {
        auram$fitPending = false;
        auram$pendingView = selectedChapter == null ? null : auram$savedViews.get(data);
    }

    @Inject(method = "getPersistedScreenData", at = @At("RETURN"))
    private void auram$saveDisplayedView(CallbackInfoReturnable<QuestScreen.PersistedData> result) {
        if (selectedChapter == null || auram$fitPending || questPanel.width <= 0 || questPanel.height <= 0) return;
        var center = auram$pendingView != null ? auram$pendingView
                : auram$currentView().offset(questPanel.width / 2.0, questPanel.height / 2.0);
        auram$savedViews.put(result.getReturnValue(), center);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"))
    private void auram$stopForRecenter(Key key, CallbackInfoReturnable<Boolean> result) {
        if (key.is(GLFW.GLFW_KEY_SPACE)) auram$stopMotion();
    }

    @Unique
    private void auram$stopMotion() {
        auram$fling.stop();
        grabbed = null;
        auram$camera = null;
    }
}
