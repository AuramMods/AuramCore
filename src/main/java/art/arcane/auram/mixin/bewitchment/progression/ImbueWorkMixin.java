package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.ritualfunction.EnchantRitualFunction", remap = false)
abstract class ImbueWorkMixin {
    @WrapOperation(method = "start", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;m_220292_(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/item/ItemStack;IZ)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack auram$imbued(RandomSource random, ItemStack gear, int level, boolean treasure,
                                   Operation<ItemStack> enchant, @Local Player payer) {
        boolean previouslyEnchanted = gear.isEnchanted();
        ItemStack result = enchant.call(random, gear, level, treasure);
        if (!previouslyEnchanted && gear.isEnchanted()) WickedProgress.work(payer, "circle/imbued_gear", 23, 2, 28);
        return result;
    }
}
