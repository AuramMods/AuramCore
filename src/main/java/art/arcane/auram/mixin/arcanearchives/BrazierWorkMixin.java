package art.arcane.auram.mixin.arcanearchives;

import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import com.aranaira.arcanearchives.storage.BrazierBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BrazierBlockEntity.class)
abstract class BrazierWorkMixin {
    @Inject(method = "route(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/item/ItemStack;",
            remap = false, at = @At("RETURN"))
    private void auram$routed(ItemStack input, boolean simulate, Player actor, CallbackInfoReturnable<ItemStack> cir) {
        if (actor != null && !simulate && cir.getReturnValue().getCount() < input.getCount()) {
            ArchiveProgress.routed(actor);
        }
    }
}
