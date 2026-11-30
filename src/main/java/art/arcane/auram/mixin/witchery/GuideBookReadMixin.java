package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.item.GuideBookItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GuideBookItem.class, remap = false)
abstract class GuideBookReadMixin {
    @Inject(method = "read", at = @At(value = "INVOKE",
            target = "Lart/arcane/witchery/network/WitcheryNetwork;openGuideBook(Lnet/minecraft/server/level/ServerPlayer;ILart/arcane/witchery/item/GuideBookItem$Volume;)V",
            shift = At.Shift.AFTER))
    private static void auram$recordRead(Level level, Player player, InteractionHand hand, GuideBookItem.Volume volume,
                                        CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (player instanceof ServerPlayer reader) WitcheryProgress.readGuide(reader);
    }
}
