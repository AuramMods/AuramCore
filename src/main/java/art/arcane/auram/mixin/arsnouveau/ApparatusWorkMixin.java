package art.arcane.auram.mixin.arsnouveau;

import art.arcane.auram.compat.arsnouveau.NouveauProgress;
import art.arcane.auram.compat.arsnouveau.NouveouaAdaptations;
import com.hollingsworth.arsnouveau.common.block.tile.EnchantingApparatusTile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(value = EnchantingApparatusTile.class, remap = false)
abstract class ApparatusWorkMixin {
    @Shadow private int counter;
    @Unique private static final String AURAM_OPERATOR = "auramNouveauOperator";
    @Unique private UUID auram$operator;

    @Inject(method = "attemptCraft", at = @At("RETURN"))
    private void auram$accepted(ItemStack catalyst, Player actor, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue()) return;
        var tile = (EnchantingApparatusTile) (Object) this;
        if (tile.getLevel() == null || tile.getLevel().isClientSide) return;
        var player = actor instanceof ServerPlayer server ? server : null;
        auram$operator = player == null ? null : player.getUUID();
        if (player != null) counter = Math.max(counter, NouveouaAdaptations.apparatusAdvance(player));
        tile.setChanged();
    }

    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/hollingsworth/arsnouveau/common/block/tile/EnchantingApparatusTile;clearItems()V", shift = At.Shift.AFTER))
    private void auram$completed(CallbackInfo ci) {
        var tile = (EnchantingApparatusTile) (Object) this;
        NouveauProgress.apparatusCompleted(tile.getLevel(), auram$operator, tile.getStack());
        auram$operator = null;
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void auram$clearCancelled(CallbackInfo ci) {
        var tile = (EnchantingApparatusTile) (Object) this;
        if (auram$operator != null && !tile.isCrafting && tile.getLevel() != null && !tile.getLevel().isClientSide) {
            auram$operator = null;
            tile.setChanged();
        }
    }

    @Inject(method = "load", at = @At("TAIL"), remap = true)
    private void auram$readOperator(CompoundTag tag, CallbackInfo ci) {
        auram$operator = tag.hasUUID(AURAM_OPERATOR) ? tag.getUUID(AURAM_OPERATOR) : null;
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"), remap = true)
    private void auram$writeOperator(CompoundTag tag, CallbackInfo ci) {
        if (auram$operator != null) tag.putUUID(AURAM_OPERATOR, auram$operator);
    }
}
