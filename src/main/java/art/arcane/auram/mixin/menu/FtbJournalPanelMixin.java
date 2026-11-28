package art.arcane.auram.mixin.menu;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestPanel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = QuestPanel.class, remap = false)
abstract class FtbJournalPanelMixin {
    @ModifyExpressionValue(method = "scrollPanel", at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftblibrary/snbt/config/BooleanValue;get()Ljava/lang/Object;"))
    private Object auram$wheelAlwaysZooms(Object oldScrollWheel) {
        return Boolean.TRUE;
    }
}
