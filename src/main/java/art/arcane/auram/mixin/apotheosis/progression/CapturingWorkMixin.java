package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.shadowsoffire.apotheosis.spawn.enchantment.CapturingEnchant;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collection;

@Mixin(value = CapturingEnchant.class, remap = false)
abstract class CapturingWorkMixin {
    @WrapOperation(method = "handleCapturing", at = @At(value = "INVOKE",
            target = "Ljava/util/Collection;add(Ljava/lang/Object;)Z"))
    private boolean auram$realCapture(Collection<ItemEntity> drops, Object drop, Operation<Boolean> original,
                                      @Local(argsOnly = true) LivingDropsEvent event) {
        boolean added = original.call(drops, drop);
        if (added && !event.isCanceled() && event.getSource().getEntity() instanceof ServerPlayer player) {
            ApotheologyProgress.capturedEgg(player);
        }
        return added;
    }
}
