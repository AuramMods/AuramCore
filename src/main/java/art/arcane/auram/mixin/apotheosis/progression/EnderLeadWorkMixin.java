package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.shadowsoffire.apotheosis.garden.EnderLeadItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EnderLeadItem.class, remap = false)
abstract class EnderLeadWorkMixin {
    @WrapMethod(method = "onLeftClickEntity")
    private boolean auram$transportedAnimal(ItemStack lead, Player player, Entity animal, Operation<Boolean> original) {
        boolean wasPresent = !animal.isRemoved();
        boolean result = original.call(lead, player, animal);
        if (result && wasPresent && animal.isRemoved()) ApotheologyProgress.led(player, false);
        return result;
    }

    @WrapOperation(method = "useOn", remap = true, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$releasedAnimal(Level level, Entity animal, Operation<Boolean> original, @Local(argsOnly = true) UseOnContext ctx) {
        boolean released = original.call(level, animal);
        if (released) ApotheologyProgress.led(ctx.getPlayer(), true);
        return released;
    }
}
