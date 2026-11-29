package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.item.GrotestqueStewItem", remap = false)
abstract class PledgeWorkMixin {
    @WrapOperation(method = "m_5922_", at = @At(value = "INVOKE",
            target = "Lmoriyashiine/bewitchment/api/component/PledgeComponent;setPledge(Ljava/lang/String;)V"))
    private void auram$pledged(@Coerce Object component, String pledge, Operation<Void> sign,
                               @Local(argsOnly = true) LivingEntity caster) {
        sign.call(component, pledge);
        WickedProgress.pledged(caster, pledge);
    }
}
