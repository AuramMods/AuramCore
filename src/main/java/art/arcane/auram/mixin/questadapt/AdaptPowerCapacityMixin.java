package art.arcane.auram.mixin.questadapt;

import art.arcane.adapt.engine.world.PlayerData;
import art.arcane.auram.compat.quests.AdaptQuestProgress;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PlayerData.class, remap = false)
public abstract class AdaptPowerCapacityMixin {
    @ModifyReturnValue(method = "getMaxPower", at = @At("RETURN"), require = 1)
    private int auram$addQuestPower(int capacity) {
        return AdaptQuestProgress.withPowerBonus((PlayerData) (Object) this, capacity);
    }
}
