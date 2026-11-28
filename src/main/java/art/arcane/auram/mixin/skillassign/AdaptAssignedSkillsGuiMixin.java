package art.arcane.auram.mixin.skillassign;

import art.arcane.adapt.engine.gui.SkillsGui;
import art.arcane.adapt.engine.world.PlayerData;
import art.arcane.adapt.engine.world.PlayerSkillLine;
import art.arcane.auram.compat.adapt.AuramSkills;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SkillsGui.class, remap = false)
public abstract class AdaptAssignedSkillsGuiMixin {
    @WrapOperation(method = "entries", at = @At(value = "INVOKE", target =
            "Lart/arcane/adapt/engine/gui/SkillsGui;resolveSkillLine(Lart/arcane/adapt/engine/world/PlayerData;"
                    + "Ljava/lang/String;ZZ)Lart/arcane/adapt/engine/world/PlayerSkillLine;"), require = 1)
    private static PlayerSkillLine auram$makeLevelZeroVisible(PlayerData data, String id, boolean debug,
                                                               boolean showAll, Operation<PlayerSkillLine> resolve) {
        // Adapt will use a temporary empty line. The following permission check filters unassigned players.
        return resolve.call(data, id, debug, showAll || AuramSkills.isManaged(id));
    }

    @Inject(method = "isSkillEntryVisible", at = @At("HEAD"), cancellable = true, require = 1)
    private static void auram$showAssignedLine(boolean permitted, boolean debug, boolean showAll,
                                               PlayerSkillLine line, int adaptations, CallbackInfoReturnable<Boolean> cir) {
        if (line != null && AuramSkills.isManaged(line.getLine())) cir.setReturnValue(permitted);
    }
}
