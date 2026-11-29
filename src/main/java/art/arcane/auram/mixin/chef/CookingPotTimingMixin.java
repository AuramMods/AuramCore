package art.arcane.auram.mixin.chef;

import art.arcane.auram.compat.chef.ChefAdaptations;
import art.arcane.auram.compat.chef.ChefPotOperator;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity;
import vectorwing.farmersdelight.common.block.entity.container.CookingPotMenu;

import java.util.UUID;

@Mixin(value = CookingPotBlockEntity.class, remap = false)
abstract class CookingPotTimingMixin implements ChefPotOperator {
    @Unique private UUID auram$operator;

    @Override
    public void auram$openFor(ServerPlayer player) {
        auram$operator = player.getUUID();
    }

    @ModifyExpressionValue(method = "processCooking", at = @At(value = "INVOKE",
            target = "Lvectorwing/farmersdelight/common/crafting/CookingPotRecipe;getCookTime()I"))
    private int auram$attendedCookingTime(int ticks) {
        var pot = (CookingPotBlockEntity) (Object) this;
        if (auram$operator == null || !(pot.getLevel() instanceof ServerLevel level)) return ticks;
        var player = level.getServer().getPlayerList().getPlayer(auram$operator);
        if (player == null || player.isRemoved() || player.level() != pot.getLevel() || !(player.containerMenu instanceof CookingPotMenu menu)
                || menu.blockEntity != pot || !menu.stillValid(player)) {
            auram$operator = null;
            return ticks;
        }
        return ChefAdaptations.shorter(ticks, ChefAdaptations.benefit(player, ChefAdaptations.Perk.POT));
    }
}
