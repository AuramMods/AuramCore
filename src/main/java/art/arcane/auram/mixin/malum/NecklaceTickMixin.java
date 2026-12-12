package art.arcane.auram.mixin.malum;

import com.sammy.malum.common.capability.MalumLivingEntityDataCapability;
import net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.sammy.malum.core.events.RuntimeEvents", remap = false)
abstract class NecklaceTickMixin {
    @Redirect(method = "onLivingTick", at = @At(value = "INVOKE", target =
            "Lcom/sammy/malum/common/item/curiosities/curios/sets/weeping/CurioWatcherNecklace;entityTick(Lnet/minecraftforge/event/entity/living/LivingEvent$LivingTickEvent;)V"))
    private static void auram$tickNecklaces(LivingTickEvent event) {
        var entity = event.getEntity();
        var data = MalumLivingEntityDataCapability.getCapabilityOptional(entity).orElse(null);
        if (data == null) return;
        if (data.watcherNecklaceCooldown > 0) data.watcherNecklaceCooldown--;
        HiddenBladeTickAccess.auram$tickCooldown(entity.level(), entity, data);
    }

    @Redirect(method = "onLivingTick", at = @At(value = "INVOKE", target =
            "Lcom/sammy/malum/common/item/curiosities/curios/sets/weeping/CurioHiddenBladeNecklace;entityTick(Lnet/minecraftforge/event/entity/living/LivingEvent$LivingTickEvent;)V"))
    private static void auram$skipSecondLookup(LivingTickEvent event) {
        // The preceding Watcher call also ran the Hidden Blade cooldown.
    }
}
