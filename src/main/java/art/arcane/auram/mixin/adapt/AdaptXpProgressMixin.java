package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.engine.world.PlayerSkillLine;
import art.arcane.auram.compat.adapt.AdaptXpProgress;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PlayerSkillLine.class, remap = false)
abstract class AdaptXpProgressMixin {
    @Shadow public abstract double getXp();
    @Shadow public abstract int getLevel();

    @ModifyReturnValue(method = "getLevelProgress", at = @At("RETURN"))
    private double auram$fillSkillProgress(double reported) {
        return AdaptXpProgress.displayFraction(getXp(), getLevel(), reported);
    }
}
