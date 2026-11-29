package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.teammetallurgy.aquaculture.item.crafting.BrewingNBT;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.common.brewing.BrewingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BrewingRecipe.class, remap = false)
abstract class AquaticBrewingMixin {
    @ModifyReturnValue(method = "getOutput(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"))
    private ItemStack auram$markAquaticPotion(ItemStack output, ItemStack base, ItemStack ingredient) {
        if (output.isEmpty() || !((Object) this instanceof BrewingNBT)
                || PotionUtils.getPotion(base) != Potions.AWKWARD
                || !(FishingProgress.is(ingredient, "leech") || FishingProgress.is(ingredient, "jellyfish"))) return output;
        var potion = output.copy();
        potion.getOrCreateTag().putBoolean(FishingProgress.BREWED, true);
        return potion;
    }
}
