package art.arcane.auram.mixin.botania;

import art.arcane.auram.compat.botania.BotaniaAdaptations;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.botania.common.block.block_entity.RunicAltarBlockEntity;

@Mixin(value = RunicAltarBlockEntity.class, remap = false)
public abstract class RunicCraftMixin {
    @Inject(method = "onUsedByWand", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lvazkii/botania/common/helper/EntityHelper;shrinkItem(Lnet/minecraft/world/entity/item/ItemEntity;)V"))
    private void auram$recordRunicCraft(Player player, ItemStack wand, Direction side, CallbackInfoReturnable<Boolean> cir) {
        if (player instanceof ServerPlayer serverPlayer) BotaniaAdaptations.runeCraft(serverPlayer);
    }
}
