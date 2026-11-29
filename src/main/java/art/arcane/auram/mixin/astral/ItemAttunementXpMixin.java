package art.arcane.auram.mixin.astral;

import art.arcane.auram.compat.astral.AstralGameplayXp;
import hellfirepvp.astralsorcery.common.advancement.ItemAttunementTrigger;
import hellfirepvp.astralsorcery.common.constellation.BaseConstellation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemAttunementTrigger.class, remap = false)
abstract class ItemAttunementXpMixin {
    @Inject(method = "trigger", at = @At("TAIL"))
    private void auram$awardItemAttunement(ServerPlayer player, BaseConstellation constellation,
                                         ItemStack item, CallbackInfo ci) {
        AstralGameplayXp.itemAttuned(player, item);
    }
}
