package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.scroll.HotbarScrollInput;
import art.arcane.auram.client.scroll.SmoothScrolling;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
public abstract class HotbarScrollMixin {
    @Unique private static final int AURAM_SLOT_STRIDE = 20;
    @Unique private double auram$selectedX;
    @Unique private Inventory auram$inventory;

    @Shadow protected int screenWidth;
    @Shadow protected abstract Player getCameraPlayer();

    @WrapOperation(method = "renderHotbar", at = @At(value = "INVOKE", ordinal = 1, target =
            "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"))
    private void auram$animateSelection(GuiGraphics graphics, ResourceLocation texture, int x, int y,
                                        int u, int v, int w, int h, Operation<Void> blit) {
        Player player = getCameraPlayer();
        if (player == null) {
            blit.call(graphics, texture, x, y, u, v, w, h);
            return;
        }
        Inventory inventory = player.getInventory();
        int wraps = ((HotbarScrollInput) inventory).auram$consumeWraps();
        var settings = SmoothScrolling.settings();
        double smoothness = settings.hotbar();
        if (smoothness == 0) {
            auram$inventory = null;
            blit.call(graphics, texture, x, y, u, v, w, h);
            return;
        }

        int trackWidth = (Inventory.getSelectionSize() - 1) * AURAM_SLOT_STRIDE + w;
        int target = inventory.selected * AURAM_SLOT_STRIDE;
        if (inventory != auram$inventory) {
            auram$inventory = inventory;
            auram$selectedX = target;
        } else {
            if (settings.rollover()) auram$selectedX -= (double) wraps * trackWidth;
            auram$selectedX = SmoothScrolling.advance(auram$selectedX, target, smoothness);
        }

        int start = screenWidth / 2 - trackWidth / 2;
        int position = Math.floorMod(Math.round(auram$selectedX), trackWidth);
        int firstWidth = Math.min(w, trackWidth - position);
        blit.call(graphics, texture, start + position, y, u, v, firstWidth, h);
        if (firstWidth < w) {
            blit.call(graphics, texture, start, y, u + firstWidth, v, w - firstWidth, h);
        }
    }
}
