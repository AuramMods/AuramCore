package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.ritualfunction.BindFamiliarRitualFunction", remap = false)
abstract class FamiliarWorkMixin {
    @WrapOperation(method = "start", at = @At(value = "INVOKE",
            target = "Lmoriyashiine/bewitchment/common/world/BWUniversalWorldState;m_77762_()V"))
    private void auram$bound(@Coerce Object worldState, Operation<Void> save,
                             @Local Player owner, @Local LivingEntity familiar) {
        save.call(worldState);
        WickedProgress.work(owner, "familiar/bound", 25, 0, 0);
        var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(familiar.getType());
        WickedProgress.work(owner, "familiar/" + id.getPath(), 12, 0, 0);
    }
}
