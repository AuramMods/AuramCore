package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedAdaptations;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.api.item.SigilItem", remap = false)
abstract class SigilWorkMixin {
    @WrapOperation(method = "m_6225_", at = @At(value = "INVOKE",
            target = "Lmoriyashiine/bewitchment/common/block/entity/interfaces/SigilHolder;setUses(I)V"))
    private void auram$applySigil(@Coerce Object holder, int uses, Operation<Void> apply,
                                  @Local(argsOnly = true) UseOnContext context) {
        var player = context.getPlayer();
        apply.call(holder, WickedAdaptations.addedDuration(player, WickedAdaptations.Perk.SIGIL, uses));
        WickedProgress.work(player, "ward/sigil", 13, 2, 28);
        WickedProgress.work(player, "ward/" + WickedProgress.itemPath(context.getItemInHand()), 10, 0, 0);
    }
}
