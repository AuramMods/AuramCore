package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenProgress;
import net.minecraft.advancements.critereon.TameAnimalTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.TamableAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TameAnimalTrigger.class)
abstract class FamiliarTameMixin {
    @Inject(method = "trigger", at = @At("RETURN"))
    private void wicken$tamed(ServerPlayer player, Animal animal, CallbackInfo ci) {
        if (animal instanceof TamableAnimal familiar) WickenProgress.familiar(player, familiar);
    }
}
