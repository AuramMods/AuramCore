package art.arcane.auram.mixin.relics;

import net.createmod.ponder.enums.PonderKeybinds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "it.hurts.sskirillss.relics.client.handlers.DescriptionHandler", remap = false)
abstract class ResearchKeyMixin {
    @Redirect(method = "onPlayerTick", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/gui/screens/Screen;hasShiftDown()Z"))
    private static boolean auram$holdToResearch() {
        return Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> && PonderKeybinds.PONDER.isDown();
    }

    @Inject(method = "onItemTooltip", at = @At("TAIL"))
    private static void auram$showResearchKey(ItemTooltipEvent event, CallbackInfo callback) {
        var lines = event.getToolTip().listIterator();
        while (lines.hasNext()) {
            Component line = lines.next();
            if (line.getContents() instanceof TranslatableContents text && text.getKey().equals("tooltip.relics.researching.info")) {
                String key = PonderKeybinds.PONDER.message().getString();
                String prompt = line.plainCopy().getString().replace("[Shift]", "[" + key + "]");
                var updated = Component.literal(prompt).setStyle(line.getStyle());
                updated.getSiblings().addAll(line.getSiblings());
                lines.set(updated);
                return;
            }
        }
    }
}
