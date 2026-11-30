package art.arcane.auram.mixin.adventuring;

import art.arcane.auram.compat.terramity.AdventuringProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "net.mcreator.terramity.procedures.MerlinDeathProcProcedure",
        "net.mcreator.terramity.procedures.CirceDeathProcProcedure"
}, remap = false)
public abstract class WizardDefeatMixin {
    @WrapOperation(method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/entity/Entity;)V",
            at = @At(value = "INVOKE", target =
                    "Lnet/minecraft/network/syncher/SynchedEntityData;set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V",
                    remap = true))
    private static void auram$proveWizardDefeat(SynchedEntityData data, EntityDataAccessor<?> flag, Object value,
                                                Operation<Void> original, @Local(argsOnly = true) Event event) {
        boolean alreadyDefeated = Boolean.TRUE.equals(data.get(flag));
        original.call(data, flag, value);
        // Terramity cancels the ordinary death and marks the wizard defeated so the ritual can continue.
        if (!alreadyDefeated && Boolean.TRUE.equals(value) && event instanceof LivingDeathEvent death)
            AdventuringProgress.encounterDefeated(death.getEntity(), death.getSource());
    }
}
