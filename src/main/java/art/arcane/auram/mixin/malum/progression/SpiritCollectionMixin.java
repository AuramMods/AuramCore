package art.arcane.auram.mixin.malum.progression;

import art.arcane.auram.compat.malum.MalumProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.sammy.malum.core.handlers.SpiritHarvestHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = SpiritHarvestHandler.class, remap = false)
public class SpiritCollectionMixin {
    @WrapMethod(method = "pickupSpirit")
    private static void auram$recordCollection(LivingEntity collector, ItemStack stack, Operation<Void> original) {
        var spirit = stack.copy();
        original.call(collector, stack);
        if (collector instanceof Player player) MalumProgress.spiritCollected(player, spirit);
    }
}
