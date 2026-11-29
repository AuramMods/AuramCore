package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedAdaptations;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.entity.living.DemonEntity$DemonTradeOffer", remap = false)
abstract class InfernalTradeMixin {
    @WrapOperation(method = "apply", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lmoriyashiine/bewitchment/common/entity/DemonMerchant;getCurrentCustomer()Lnet/minecraft/world/entity/player/Player;"))
    private Player auram$customer(@Coerce Object merchant, Operation<Player> getCustomer,
                                  @Share("wickedCustomer") LocalRef<Player> customer) {
        Player player = getCustomer.call(merchant);
        customer.set(player);
        return player;
    }

    @WrapOperation(method = "apply", at = @At(value = "INVOKE",
            target = "Lmoriyashiine/bewitchment/common/entity/living/DemonEntity$DemonTradeOffer;getDuration()I"))
    private int auram$duration(@Coerce Object offer, Operation<Integer> duration,
                               @Share("wickedCustomer") LocalRef<Player> customer) {
        return WickedAdaptations.addedDuration(customer.get(), WickedAdaptations.Perk.PACT, duration.call(offer));
    }

    @WrapOperation(method = "apply", at = @At(value = "INVOKE",
            target = "Lmoriyashiine/bewitchment/api/component/ContractsComponent;addContract(Lmoriyashiine/bewitchment/api/registry/Contract$Instance;)V"))
    private void auram$signed(@Coerce Object contracts, @Coerce Object contract, Operation<Void> add,
                              @Share("wickedCustomer") LocalRef<Player> customer) {
        add.call(contracts, contract);
        WickedProgress.work(customer.get(), "demon/trade", 17, 2, 32);
        WickedProgress.work(customer.get(), "demon/contract", 19, 0, 0);
    }
}
