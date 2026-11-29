package art.arcane.auram.mixin.botania;

import art.arcane.auram.compat.botania.BotaniaProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.botania.common.block.block_entity.AlfheimPortalBlockEntity;

import java.util.List;
import java.util.UUID;

@Mixin(value = AlfheimPortalBlockEntity.class, remap = false)
public abstract class AlfheimOpeningMixin {
    @Unique
    private UUID auram$portalOpener;

    @Inject(method = "onUsedByWand", at = @At("RETURN"))
    private void auram$rememberOpeningPlayer(Player player, ItemStack wand, Direction side, CallbackInfoReturnable<Boolean> cir) {
        var portal = (AlfheimPortalBlockEntity) (Object) this;
        if (cir.getReturnValueZ() && portal.getLevel() != null && !portal.getLevel().isClientSide) {
            auram$portalOpener = player instanceof ServerPlayer ? player.getUUID() : null;
        }
    }

    @WrapOperation(method = "lightPylons", at = @At(value = "INVOKE",
            target = "Lvazkii/botania/common/block/block_entity/AlfheimPortalBlockEntity;consumeMana(Ljava/util/List;IZ)Z"))
    private boolean auram$recordFundedOpening(AlfheimPortalBlockEntity portal, List<BlockPos> pylons,
                                             int cost, boolean close, Operation<Boolean> original) {
        boolean paid = original.call(portal, pylons, cost, close);
        UUID opener = auram$portalOpener;
        auram$portalOpener = null;
        if (paid && opener != null && portal.getLevel() != null
                && portal.getLevel().getPlayerByUUID(opener) instanceof ServerPlayer player) {
            BotaniaProgress.alfheimOpened(player);
        }
        return paid;
    }
}
