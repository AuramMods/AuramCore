package art.arcane.auram.mixin.questadapt;

import art.arcane.auram.compat.dimensions.DimensionJournalNetwork;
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
        if (!DimensionJournalNetwork.canSee(listener == null ? null : listener.getConnection(),
                ((Chapter) (Object) this).getFilename())) {
            result.setReturnValue(false);
        }
    }
}
