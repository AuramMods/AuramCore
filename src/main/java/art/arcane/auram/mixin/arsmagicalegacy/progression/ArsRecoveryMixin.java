package art.arcane.auram.mixin.arsmagicalegacy.progression;

import art.arcane.auram.compat.ars.ArsAdaptations;
import com.github.minecraftschurlimods.arsmagicalegacy.api.magic.IBurnoutHelper;
import com.github.minecraftschurlimods.arsmagicalegacy.api.magic.IManaHelper;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.github.minecraftschurlimods.arsmagicalegacy.common.handler.TickHandler", remap = false)
public class ArsRecoveryMixin {
    @WrapOperation(method = "manaAndBurnoutRegen", at = @At(value = "INVOKE",
            target = "Lcom/github/minecraftschurlimods/arsmagicalegacy/api/magic/IManaHelper;increaseMana(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean auram$manaRecovery(IManaHelper helper, LivingEntity player, float amount, Operation<Boolean> original) {
        return original.call(helper, player, ArsAdaptations.amplify(player, ArsAdaptations.Ability.MANA, amount));
    }

    @WrapOperation(method = "manaAndBurnoutRegen", at = @At(value = "INVOKE",
            target = "Lcom/github/minecraftschurlimods/arsmagicalegacy/api/magic/IBurnoutHelper;decreaseBurnout(Lnet/minecraft/world/entity/LivingEntity;F)Z"))
    private static boolean auram$burnoutRecovery(IBurnoutHelper helper, LivingEntity player, float amount, Operation<Boolean> original) {
        return original.call(helper, player, ArsAdaptations.amplify(player, ArsAdaptations.Ability.COOL, amount));
    }
}
