package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.ThaumcraftGameplayXp;
import com.leclowndu93150.thaumaturge.content.research.ResearchProgressionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.level.BlockEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ResearchProgressionEvents.class, remap = false)
abstract class AdaptCrystalMiningXpMixin {
    @Inject(method = "onCrystalBlockBreak", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lcom/leclowndu93150/thaumaturge/content/research/ResearchProgressionEvents;grantCrystalDiscovery(Lnet/minecraft/server/level/ServerPlayer;Lcom/leclowndu93150/thaumaturge/content/research/PlayerKnowledge;)V"))
    private static void auram$awardCrystalMining(BlockEvent.BreakEvent event, CallbackInfo ci) {
        if (event.getPlayer() instanceof ServerPlayer player) ThaumcraftGameplayXp.crystalMined(player);
    }
}
