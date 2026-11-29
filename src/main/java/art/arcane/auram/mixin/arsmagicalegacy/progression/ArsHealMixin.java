package art.arcane.auram.mixin.arsmagicalegacy.progression;

import art.arcane.auram.compat.ars.ArsAdaptations;
import com.github.minecraftschurlimods.arsmagicalegacy.common.spell.component.Heal;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = Heal.class, remap = false)
public class ArsHealMixin {
    @ModifyArg(method = "invoke", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
    private float auram$restoreHealth(float amount, @Local(argsOnly = true) LivingEntity caster) {
        return ArsAdaptations.amplify(caster, ArsAdaptations.Ability.HEAL, amount);
    }
}
