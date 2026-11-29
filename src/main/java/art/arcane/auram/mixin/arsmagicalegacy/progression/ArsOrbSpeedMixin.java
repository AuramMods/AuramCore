package art.arcane.auram.mixin.arsmagicalegacy.progression;

import art.arcane.auram.compat.ars.ArsAdaptations;
import com.github.minecraftschurlimods.arsmagicalegacy.common.spell.shape.Projectile;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = Projectile.class, remap = false)
public class ArsOrbSpeedMixin {
    @ModifyArg(method = "invoke", at = @At(value = "INVOKE",
            target = "Lcom/github/minecraftschurlimods/arsmagicalegacy/common/entity/Projectile;setSpeed(F)V"))
    private float auram$projectileSpeed(float amount, @Local(argsOnly = true) LivingEntity caster) {
        return ArsAdaptations.amplify(caster, ArsAdaptations.Ability.AIM, amount);
    }
}
