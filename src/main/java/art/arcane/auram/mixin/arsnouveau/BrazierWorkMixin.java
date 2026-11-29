package art.arcane.auram.mixin.arsnouveau;

import art.arcane.auram.compat.arsnouveau.NouveauProgress;
import com.hollingsworth.arsnouveau.api.ritual.AbstractRitual;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(value = RitualBrazierTile.class, remap = false)
abstract class BrazierWorkMixin {
    @Unique private static final String AURAM_CELEBRANT = "auramNouveauCelebrant";
    @Unique private UUID auram$celebrant;

    @WrapOperation(method = "startRitual(Lnet/minecraft/world/entity/player/Player;)V", at = @At(value = "INVOKE",
            target = "Lcom/hollingsworth/arsnouveau/api/ritual/AbstractRitual;onStart(Lnet/minecraft/world/entity/player/Player;)V"))
    private void auram$started(AbstractRitual ritual, Player actor, Operation<Void> original) {
        original.call(ritual, actor);
        var tile = (RitualBrazierTile) (Object) this;
        if (tile.getLevel() == null || tile.getLevel().isClientSide) return;
        auram$celebrant = actor instanceof ServerPlayer player && (ritual.isRunning() || ritual.isDone()) ? player.getUUID() : null;
        tile.setChanged();
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/hollingsworth/arsnouveau/api/ritual/AbstractRitual;onEnd()V"))
    private void auram$finished(AbstractRitual ritual, Operation<Void> original) {
        original.call(ritual);
        var tile = (RitualBrazierTile) (Object) this;
        NouveauProgress.ritualCompleted(tile.getLevel(), auram$celebrant, ritual.getRegistryName());
        auram$celebrant = null;
    }

    @Inject(method = "load", at = @At("TAIL"), remap = true)
    private void auram$readCelebrant(CompoundTag tag, CallbackInfo ci) {
        auram$celebrant = tag.hasUUID(AURAM_CELEBRANT) ? tag.getUUID(AURAM_CELEBRANT) : null;
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"), remap = true)
    private void auram$writeCelebrant(CompoundTag tag, CallbackInfo ci) {
        if (auram$celebrant != null) tag.putUUID(AURAM_CELEBRANT, auram$celebrant);
    }
}
