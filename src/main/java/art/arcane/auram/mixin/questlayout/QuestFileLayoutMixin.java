package art.arcane.auram.mixin.questlayout;

import art.arcane.auram.compat.quests.layout.FtbQuestLayout;
import dev.ftb.mods.ftbquests.quest.BaseQuestFile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BaseQuestFile.class, remap = false)
abstract class QuestFileLayoutMixin {
    @Inject(method = {"readDataFull", "readNetDataFull"}, at = @At("RETURN"), require = 2)
    private void auram$solveChapterLayouts(CallbackInfo ci) {
        FtbQuestLayout.solve((BaseQuestFile) (Object) this);
    }
}
