package art.arcane.auram.mixin.menu;

import art.arcane.auram.map.client.FullscreenMapFling;
import art.arcane.auram.map.client.FullscreenMapZoom;
import art.arcane.auram.map.client.MapAnimation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ftb.mods.ftblibrary.ui.BaseScreen;
import dev.ftb.mods.ftblibrary.ui.input.Key;
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestPanel;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen;
import dev.ftb.mods.ftbquests.quest.Chapter;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = QuestScreen.class, remap = false)
abstract class FtbJournalNavigationMixin extends BaseScreen {
    @Shadow @Final public QuestPanel questPanel;
    @Shadow Chapter selectedChapter;
    @Shadow MouseButton grabbed;
    @Shadow int zoom;
    @Shadow double scrollWidth;
    @Shadow double scrollHeight;

    @Unique private final FullscreenMapFling auram$fling = new FullscreenMapFling();
    @Unique private FullscreenMapZoom auram$zoom;

    @Inject(method = "addZoom", at = @At("HEAD"), cancellable = true)
    private void auram$zoomAroundCursor(double wheel, CallbackInfo ci) {
        ci.cancel();
        if (wheel == 0 || selectedChapter == null) return;
        auram$fling.stop();
        grabbed = null;

        long now = System.nanoTime();
        if (auram$zoom == null) auram$zoom = new FullscreenMapZoom(zoom);
        auram$advanceZoom(now);
        double target = Mth.clamp(MapAnimation.wheelZoom(auram$zoom.targetSize(), wheel), 4, 28);
        if (target == auram$zoom.targetSize()) return;
        var client = Minecraft.getInstance();
        var window = client.getWindow();
        double mouseX = client.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
        double mouseY = client.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
        auram$zoom.retarget(target, mouseX - questPanel.getX(), mouseY - questPanel.getY(), now);
    }

    @Inject(method = {"getQuestButtonSize", "getQuestButtonSpacing"}, at = @At("RETURN"), cancellable = true)
    private void auram$useFractionalZoom(CallbackInfoReturnable<Double> result) {
        if (auram$zoom != null) result.setReturnValue(result.getReturnValueD() * auram$zoom.size() / zoom);
    }

    @Unique
    private void auram$advanceZoom(long now) {
        if (auram$zoom == null) return;
        double before = auram$zoom.size();
        if (!auram$zoom.advance(now)) return;

        double ratio = auram$zoom.size() / before;
        double anchorX = auram$zoom.cursorX();
        double anchorY = auram$zoom.cursorY();
        double x = (questPanel.getScrollX() + anchorX) * ratio - anchorX;
        double y = (questPanel.getScrollY() + anchorY) * ratio - anchorY;
        zoom = (int) Math.round(auram$zoom.size());
        // Update the native widget bounds before FTB computes hover and click positions.
        questPanel.alignWidgets();
        auram$setScroll(x, y);
    }

    @Override
    public void updateMouseOver(int mouseX, int mouseY) {
        if (selectedChapter != null) {
            long now = System.nanoTime();
            auram$advanceZoom(now);
            var offset = auram$fling.advance(now);
            if (offset.x() != 0 || offset.y() != 0) {
                auram$setScroll(questPanel.getScrollX() + offset.x(), questPanel.getScrollY() + offset.y());
            }
        }
        super.updateMouseOver(mouseX, mouseY);
    }

    @Override
    public boolean mousePressed(MouseButton button) {
        auram$fling.stop();
        boolean handled = super.mousePressed(button);
        if (handled && button.isLeft() && grabbed == button) auram$fling.begin(System.nanoTime());
        return handled;
    }

    @Override
    public boolean mouseDragged(int button, double dx, double dy) {
        if (button != MouseButton.LEFT.id || grabbed != MouseButton.LEFT || anyModalPanelOpen()) {
            return super.mouseDragged(button, dx, dy);
        }
        double beforeX = questPanel.getScrollX();
        double beforeY = questPanel.getScrollY();
        auram$setScroll(beforeX - dx, beforeY - dy);
        auram$fling.drag(System.nanoTime(), questPanel.getScrollX() - beforeX, questPanel.getScrollY() - beforeY);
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
        // The native middle-button selection box still uses the render path.
        return false;
    }

    @Inject(method = "selectChapter", at = @At("HEAD"))
    private void auram$stopForChapterChange(Chapter chapter, CallbackInfo ci) {
        if (chapter != selectedChapter) auram$stopMotion();
    }

    @Inject(method = {"scrollTo", "onClosed"}, at = @At("HEAD"))
    private void auram$stopForViewChange(CallbackInfo ci) {
        auram$stopMotion();
    }

    @Inject(method = "restorePersistedScreenData", at = @At("HEAD"))
    private void auram$restoreNativeZoom(CallbackInfo ci) {
        auram$stopMotion();
        auram$zoom = null;
    }

    @Inject(method = "keyPressed", at = @At("HEAD"))
    private void auram$stopForRecenter(Key key, CallbackInfoReturnable<Boolean> result) {
        if (key.is(GLFW.GLFW_KEY_SPACE)) auram$stopMotion();
    }

    @Unique
    private void auram$stopMotion() {
        auram$fling.stop();
        grabbed = null;
        if (auram$zoom != null) auram$zoom.stop();
    }

    @Unique
    private void auram$setScroll(double x, double y) {
        double maxX = scrollWidth - questPanel.width;
        double maxY = scrollHeight - questPanel.height;
        questPanel.setScrollX(maxX > 0 ? Mth.clamp(x, 0, maxX) : maxX / 2);
        questPanel.setScrollY(maxY > 0 ? Mth.clamp(y, 0, maxY) : maxY / 2);
    }
}
