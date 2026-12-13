package art.arcane.auram.mixin.ftbquests;

import art.arcane.auram.join.QuestDefinitionWire;
import dev.ftb.mods.ftbquests.quest.BaseQuestFile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;

@Mixin(value = BaseQuestFile.class, remap = false)
abstract class PackedQuestDefinitionsMixin {
    @Inject(method = "readDataFull", at = @At("HEAD"))
    private void auram$definitionsReplaced(Path directory, CallbackInfo ci) {
        if (this instanceof QuestDefinitionWire.Revision revision) revision.auram$invalidateDefinitions();
    }

    // readDataFull has populated and ordered every definition here. Its remaining work
    // publishes the loot-crate registry, fires custom-task events and marks the live file dirty.
    @Inject(method = "readDataFull", at = @At(value = "INVOKE", target =
            "Ldev/ftb/mods/ftbquests/quest/BaseQuestFile;updateLootCrates()V"), cancellable = true)
    private void auram$finishDetachedRead(Path directory, CallbackInfo ci) {
        if ((Object) this instanceof QuestDefinitionWire.PackedFile) ci.cancel();
    }
}
