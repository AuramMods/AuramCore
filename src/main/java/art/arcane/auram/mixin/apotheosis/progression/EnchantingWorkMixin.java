package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyAdaptations;
import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.shadowsoffire.apotheosis.advancements.EnchantedTrigger;
import dev.shadowsoffire.apotheosis.ench.Ench;
import dev.shadowsoffire.apotheosis.ench.table.ApothEnchantmentMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = ApothEnchantmentMenu.class, remap = false)
abstract class EnchantingWorkMixin {
    @WrapOperation(method = "lambda$clickMenuButton$0", at = @At(value = "INVOKE",
            target = "Ldev/shadowsoffire/placebo/util/EnchantmentUtils;chargeExperience(Lnet/minecraft/world/entity/player/Player;I)Z"))
    private boolean auram$paidExperience(Player player, int cost, Operation<Boolean> original) {
        return original.call(player, ApotheologyAdaptations.enchantCost(player, cost));
    }

    @WrapOperation(method = "lambda$clickMenuButton$0", at = @At(value = "INVOKE",
            target = "Ldev/shadowsoffire/apotheosis/advancements/EnchantedTrigger;trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;IFFFF)V"))
    private void auram$completedEnchant(EnchantedTrigger trigger, ServerPlayer player, ItemStack input, int level,
                                        float eterna, float quanta, float arcana, float rectification,
                                        Operation<Void> original, @Local List<EnchantmentInstance> enchantments) {
        original.call(trigger, player, input, level, eterna, quanta, arcana, rectification);
        var menu = (ApothEnchantmentMenu) (Object) this;
        ApotheologyProgress.enchanted(player, menu.getSlot(0).getItem(),
                enchantments.get(0).enchantment == Ench.Enchantments.INFUSION.get());
    }
}
