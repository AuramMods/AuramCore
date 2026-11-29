package art.arcane.auram.mixin.bloodmagic;

import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wayoftime.bloodmagic.common.tile.TileMasterRitualStone;
import wayoftime.bloodmagic.ritual.Ritual;

@Mixin(value = TileMasterRitualStone.class, remap = false)
abstract class RitualActivationMixin {
    @Inject(method = "activateRitual", at = @At("RETURN"))
    private void auram$creditActivation(ItemStack crystal, Player player, Ritual ritual, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) BloodMagicProgress.activatedRitual(player, ritual);
    }
}
