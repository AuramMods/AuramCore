package art.arcane.auram.mixin.botania;

import art.arcane.auram.compat.botania.BotaniaAdaptations;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vazkii.botania.common.item.equipment.armor.manasteel.ManasteelArmorItem;

import java.util.function.Consumer;

@Mixin(value = ManasteelArmorItem.class, remap = false)
public abstract class ManasteelArmorWearMixin {
    @ModifyVariable(method = "damageItem", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int auram$reduceArmorWear(int amount, ItemStack stack, int incoming, LivingEntity holder, Consumer<?> onBreak) {
        return holder instanceof ServerPlayer player ? BotaniaAdaptations.armorWear(player, amount) : amount;
    }
}
