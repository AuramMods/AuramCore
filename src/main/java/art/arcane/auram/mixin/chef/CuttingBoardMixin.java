package art.arcane.auram.mixin.chef;

import art.arcane.auram.compat.chef.ChefAdaptations;
import art.arcane.auram.compat.chef.ChefProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vectorwing.farmersdelight.common.block.entity.CuttingBoardBlockEntity;
import vectorwing.farmersdelight.common.tag.ForgeTags;

import java.util.function.Consumer;

@Mixin(value = CuttingBoardBlockEntity.class, remap = false)
abstract class CuttingBoardMixin {
    @WrapMethod(method = "processStoredItemUsingTool")
    private boolean auram$completedCut(ItemStack tool, Player actor, Operation<Boolean> original) {
        var board = (CuttingBoardBlockEntity) (Object) this;
        var stored = board.getStoredItem();
        String ingredient = stored.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stored.getItem()).toString();
        boolean knife = tool.is(ForgeTags.TOOLS_KNIVES);
        boolean success = original.call(tool, actor);
        if (success && ingredient != null && actor instanceof ServerPlayer player) {
            ChefProgress.work(player, "cutting/board", 10, "board", 0, 0);
            if (knife) ChefProgress.work(player, "cutting/knife", 6, "board", 0, 0);
            ChefProgress.work(player, "cut/" + ingredient, 5, "cutting", 1, 22);
        }
        return success;
    }

    @WrapOperation(method = "lambda$processStoredItemUsingTool$2", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;m_41622_(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V")
    })
    private void auram$knifeCare(ItemStack tool, int damage, LivingEntity actor, Consumer<LivingEntity> onBreak, Operation<Void> original) {
        if (damage == 1 && actor instanceof ServerPlayer player && tool.is(ForgeTags.TOOLS_KNIVES)) {
            int chance = ChefAdaptations.benefit(player, ChefAdaptations.Perk.KNIFE);
            if (chance > 0 && player.getRandom().nextInt(100) < chance) return;
        }
        original.call(tool, damage, actor, onBreak);
    }
}
