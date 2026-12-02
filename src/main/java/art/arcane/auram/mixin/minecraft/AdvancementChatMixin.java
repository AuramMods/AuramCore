package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.origin.ZeroDimension;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.network.chat.Component;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerAdvancements.class)
abstract class AdvancementChatMixin {
    @Shadow private ServerPlayer player;

    @Inject(method = "award", at = @At("HEAD"), cancellable = true)
    private void auram$blockAdvancementGrantsInZero(Advancement advancement, String criterion,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (ZeroDimension.contains(player.level())) cir.setReturnValue(false);
    }

    @WrapWithCondition(method = "checkForAutomaticTriggers", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/advancements/AdvancementRewards;grant(Lnet/minecraft/server/level/ServerPlayer;)V"))
    private boolean auram$blockAutomaticAdvancementRewardsInZero(AdvancementRewards rewards, ServerPlayer player) {
        return !ZeroDimension.contains(player.level());
    }

    @WrapWithCondition(method = "award", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private boolean auram$skipAdvancementBroadcast(PlayerList players, Component message, boolean overlay) {
        return false;
    }
}
