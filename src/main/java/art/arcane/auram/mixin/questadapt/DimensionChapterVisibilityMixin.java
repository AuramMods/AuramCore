package art.arcane.auram.mixin.questadapt;

import art.arcane.auram.compat.dimensions.DimensionJournalNetwork;
import art.arcane.auram.origin.ArcaneOriginQuests;
import art.arcane.auram.origin.OriginApi;
import art.arcane.auram.origin.OriginNetwork;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.TeamData;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Chapter.class, remap = false)
abstract class DimensionChapterVisibilityMixin {
    @Inject(method = "isVisible", at = @At("HEAD"), cancellable = true)
    private void auram$hideChaptersBeforeArrival(TeamData team, CallbackInfoReturnable<Boolean> result) {
        if (team.getFile().isServerSide()) return;
        var listener = Minecraft.getInstance().getConnection();
        var connection = listener == null ? null : listener.getConnection();
        var filename = ((Chapter) (Object) this).getFilename();
        if (ArcaneOriginQuests.CHAPTER.equals(filename)) {
            var state = connection == null ? null : OriginNetwork.clientState(connection);
            if (state == null || !OriginApi.ARCANE.equals(state.selected())) result.setReturnValue(false);
        } else if (!DimensionJournalNetwork.canSee(connection, filename)) {
            result.setReturnValue(false);
        }
    }
}
