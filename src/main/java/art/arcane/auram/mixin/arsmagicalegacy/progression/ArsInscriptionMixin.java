package art.arcane.auram.mixin.arsmagicalegacy.progression;

import art.arcane.auram.compat.ars.ArsProgress;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(targets = "com.github.minecraftschurlimods.arsmagicalegacy.common.block.inscriptiontable.InscriptionTableMenu$InscriptionTableSlot", remap = false)
public class ArsInscriptionMixin {
    @Inject(method = "tryRemove", at = @At("RETURN"), remap = true)
    private void auram$recordWrittenSpell(int amount, int maximum, Player actor,
                                          CallbackInfoReturnable<Optional<ItemStack>> cir) {
        if (actor instanceof ServerPlayer player) {
            cir.getReturnValue().ifPresent(stack -> ArsProgress.inscribed(player, stack));
        }
    }
}
