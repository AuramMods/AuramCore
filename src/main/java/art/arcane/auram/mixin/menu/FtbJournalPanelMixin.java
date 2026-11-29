package art.arcane.auram.mixin.menu;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestPanel;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = QuestPanel.class, remap = false)
abstract class FtbJournalPanelMixin {
    @ModifyExpressionValue(method = "drawStatusBar", at = @At(value = "FIELD",
            target = "Ldev/ftb/mods/ftbquests/client/gui/quests/QuestPanel;height:I", opcode = Opcodes.GETFIELD))
    private int auram$anchorStatusBarToPanelBottom(int height) {
        // The editor draws the footer in screen coordinates while height is panel-relative.
        return ((QuestPanel) (Object) this).getY() + height;
    }

    @ModifyExpressionValue(method = "scrollPanel", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftblibrary/snbt/config/BooleanValue;get()Ljava/lang/Object;"))
    private Object auram$wheelAlwaysZooms(Object oldScrollWheel) {
        return Boolean.TRUE;
    }
}
