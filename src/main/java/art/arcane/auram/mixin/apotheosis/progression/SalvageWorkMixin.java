package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyAdaptations;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.shadowsoffire.apotheosis.adventure.affix.salvaging.SalvagingMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = SalvagingMenu.class, remap = false)
abstract class SalvageWorkMixin {
    @Shadow @Final protected Player player;

    @WrapOperation(method = "salvageAll", at = @At(value = "INVOKE",
            target = "Ldev/shadowsoffire/apotheosis/adventure/affix/salvaging/SalvagingMenu;salvageItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"))
    private List<ItemStack> auram$reclaimedMaterials(Level level, ItemStack input, Operation<List<ItemStack>> original) {
        List<ItemStack> outputs = original.call(level, input);
        if (outputs.stream().anyMatch(out -> !out.isEmpty())) {
            ApotheologyAdaptations.salvage(player, level, input, outputs);
        }
        return outputs;
    }
}
