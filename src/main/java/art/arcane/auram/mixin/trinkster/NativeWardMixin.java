package art.arcane.auram.mixin.trinkster;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.compat.trinkster.TrinksterAdaptations;
import art.arcane.auram.compat.trinkster.TrinksterProgress;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mcjty.fancytrinkets.setup.ForgeEventHandlers;
import com.mcjty.fancytrinkets.setup.Registration;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import top.theillusivec4.curios.api.CuriosApi;

@Mixin(value = ForgeEventHandlers.class, remap = false)
abstract class NativeWardMixin {
    @ModifyExpressionValue(method = "lambda$onLivingDamageEvent$0", at = @At(value = "INVOKE",
            target = "Lcom/mcjty/fancytrinkets/playerdata/PlayerEffects;getDamageReduction(Ljava/lang/String;)F"))
    private static float auram$remainingDamage(float factor, @Local(argsOnly = true) LivingDamageEvent event) {
        if (!(factor > 0 && factor < 1) || !(event.getAmount() > 0)
                || !(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return factor;
        String kind = event.getSource().getMsgId();
        if (!auram$hasMatchingWard(player, kind, factor)) return factor;
        int percent = TrinksterAdaptations.benefit(player, TrinksterAdaptations.Perk.WARD);
        TrinksterProgress.work(player, "effects/ward", 12, "ward", 1, 10);
        return percent > 0 ? factor * (percent / 100f) : factor;
    }

    private static boolean auram$hasMatchingWard(ServerPlayer player, String kind, float factor) {
        return CuriosApi.getCuriosInventory(player).map(handler -> handler.findFirstCurio(stack -> {
            if (TrinksterProgress.variant(player.level(), stack) == null) return false;
            var trinket = stack.getCapability(Registration.TRINKET_ITEM_CAPABILITY).resolve().orElse(null);
            if (trinket == null) return false;
            var found = new boolean[1];
            trinket.forAllEffects(player.level(), stack, (effect, index) -> {
                if (effect instanceof NativeWardAccess ward && kind.equals(ward.auram$damageKind())
                        && Float.compare(ward.auram$damageFactor(), factor) == 0) found[0] = true;
            });
            return found[0];
        }).isPresent()).orElse(false);
    }
}
