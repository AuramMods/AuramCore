package art.arcane.auram.mixin.botania;

import art.arcane.auram.compat.botania.BotaniaGameplayXp;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vazkii.botania.common.advancements.CorporeaRequestTrigger;

@Mixin(value = CorporeaRequestTrigger.class, remap = false)
abstract class CorporeaRequestXpMixin {
    @Inject(method = "trigger", at = @At("TAIL"))
    private void auram$awardExtractedItems(ServerPlayer player, ServerLevel level, BlockPos pos, int extracted,
                                          CallbackInfo ci) {
        BotaniaGameplayXp.corporea(player, extracted);
    }
}
