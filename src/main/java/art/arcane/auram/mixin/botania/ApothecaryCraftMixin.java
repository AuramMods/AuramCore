package art.arcane.auram.mixin.botania;

import art.arcane.auram.compat.botania.BotaniaAdaptations;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.botania.common.block.block_entity.PetalApothecaryBlockEntity;

@Mixin(value = PetalApothecaryBlockEntity.class, remap = false)
public abstract class ApothecaryCraftMixin {
    @Inject(method = "collideEntityItem", at = @At(value = "INVOKE",
            target = "Lvazkii/botania/common/helper/EntityHelper;shrinkItem(Lnet/minecraft/world/entity/item/ItemEntity;)V"))
    private void auram$recordApothecaryCraft(ItemEntity reagent, CallbackInfoReturnable<Boolean> cir) {
        BotaniaAdaptations.apothecaryCraft(reagent.getOwner(), reagent.getItem());
    }
}
