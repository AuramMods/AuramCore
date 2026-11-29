package art.arcane.auram.mixin.arcanearchives;

import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import com.aranaira.arcanearchives.storage.RadiantAmphoraItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RadiantAmphoraItem.class)
abstract class AmphoraWorkMixin {
    @Inject(method = "use", at = @At("RETURN"))
    private void auram$transferred(Level level, Player actor, InteractionHand hand,
                                  CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (level instanceof ServerLevel && cir.getReturnValue().getResult() == InteractionResult.CONSUME) {
            ArchiveProgress.transferred(actor);
        }
    }
}
