package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.StaticIngredientTooltips;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(ItemStack.class)
abstract class JeiStaticItemHintMixin {
    @WrapOperation(method = "getTooltipLines", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/Item;appendHoverText(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Ljava/util/List;Lnet/minecraft/world/item/TooltipFlag;)V"))
    private void auram$appendStaticHint(Item item, ItemStack stack, Level level, List<Component> lines,
                                        TooltipFlag flag, Operation<Void> original) {
        if (!StaticIngredientTooltips.append(item, lines)) original.call(item, stack, level, lines, flag);
    }
}
