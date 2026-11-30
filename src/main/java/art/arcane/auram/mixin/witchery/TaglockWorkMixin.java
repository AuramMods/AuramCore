package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.item.TaglockItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TaglockItem.class, remap = false)
abstract class TaglockWorkMixin {
    @Inject(method = "bind", at = @At("TAIL"))
    private static void auram$recordTaglock(ServerPlayer player, InteractionHand hand, LivingEntity target, CallbackInfo ci) {
        WitcheryProgress.boundTaglock(player, target == player);
    }
}
