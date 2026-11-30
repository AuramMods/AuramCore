package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.block.entity.AltarBlockEntity;
import art.arcane.witchery.block.entity.WitchesCauldronBlockEntity;
import art.arcane.witchery.brewing.CauldronRitualRecipe;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = WitchesCauldronBlockEntity.class, remap = false)
abstract class FixedCauldronMixin {
    @Shadow private ResourceLocation ritual;

    @WrapOperation(method = "acceptDroppedItem", at = @At(value = "INVOKE",
            target = "Lart/arcane/witchery/block/entity/WitchesCauldronBlockEntity;addIngredient(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)I"))
    private int auram$attributeCauldronTrigger(WitchesCauldronBlockEntity cauldron, ServerLevel server,
                                              ItemStack offered, Operation<Integer> original, ItemEntity drop) {
        ResourceLocation previous = ritual;
        int consumed = original.call(cauldron, server, offered);
        if (consumed > 0 && ritual != null && !ritual.equals(previous)) {
            WitcheryProgress.setOperator(cauldron, drop.getOwner() instanceof ServerPlayer player ? player : null);
        }
        return consumed;
    }

    @WrapMethod(method = "completeRitual")
    private boolean auram$finishAttributedCauldron(ServerLevel level, BlockPos pos, CauldronRitualRecipe recipe,
                                                    AltarBlockEntity altar, int power, Operation<Boolean> original) {
        var operator = WitcheryProgress.operator((WitchesCauldronBlockEntity) (Object) this);
        boolean finished = original.call(level, pos, recipe, altar, power);
        if (finished && recipe.summon() == null) WitcheryProgress.finishedCauldron(operator, recipe.id());
        return finished;
    }

    @Inject(method = "clearMixture", at = @At("HEAD"))
    private void auram$releaseCauldronOperator(CallbackInfo ci) {
        WitcheryProgress.setOperator((WitchesCauldronBlockEntity) (Object) this, null);
    }
}
