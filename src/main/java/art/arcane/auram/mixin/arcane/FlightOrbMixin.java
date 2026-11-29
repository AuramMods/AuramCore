package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.compat.arcane.ArcaneAdaptations;
import art.arcane.auram.compat.arcane.ArcaneProgress;
import art.arcane.auram.compat.arcane.ArcaneFlightCounters;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.stal111.forbidden_arcanus.common.item.OrbOfTemporaryFlightItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.valhelsia.valhelsia_core.api.common.counter.capability.CounterProvider;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = OrbOfTemporaryFlightItem.class, remap = false)
abstract class FlightOrbMixin {
    @WrapMethod(method = "use", remap = true)
    private InteractionResultHolder<ItemStack> arcane$extendedFlight(Level level, Player actor, InteractionHand hand,
                                                                      Operation<InteractionResultHolder<ItemStack>> original) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) {
            return original.call(level, actor, hand);
        }
        var counter = player.getCapability(CounterProvider.CAPABILITY).resolve()
                .map(capability -> capability.getCounter(ArcaneFlightCounters.TIMER)).orElse(null);
        if (counter == null) return original.call(level, actor, hand);
        if (!counter.isActive()) player.getPersistentData().remove(ArcaneFlightCounters.ORB_GRANTED_FLIGHT);
        int stock = counter.getValue();
        var result = original.call(level, actor, hand);
        long added = (long) counter.getValue() - stock;
        if (added > 0 && result.getResult().consumesAction()) {
            int bonus = ArcaneAdaptations.benefit(player, ArcaneAdaptations.Perk.FLIGHT);
            if (bonus > 0) {
                counter.setValue((int) Math.min(Integer.MAX_VALUE, counter.getValue() + added * bonus / 100));
            }
            ArcaneProgress.work(player, "flight/orb", 13, "flight", 1, 10);
        }
        return result;
    }
}
