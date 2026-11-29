package art.arcane.auram.mixin.chef;

import art.arcane.auram.compat.chef.ChefProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vectorwing.farmersdelight.common.registry.ModItems;

import java.util.ArrayList;
import java.util.List;

@Mixin(Block.class)
abstract class CropDropsMixin {
    @WrapOperation(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"))
    private static List<ItemStack> auram$checkedHarvest(BlockState state, ServerLevel level, BlockPos pos, BlockEntity blockEntity,
                                                       Entity actor, ItemStack tool, Operation<List<ItemStack>> original) {
        var drops = original.call(state, level, pos, blockEntity, actor, tool);
        if (!(actor instanceof ServerPlayer player)) return drops;
        var produce = ChefProgress.produce(state);
        if (produce.isEmpty() || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) return drops;
        boolean ricePanicle = produce.is(ModItems.RICE_PANICLE.get());
        var harvested = drops.stream().filter(stack -> stack.is(produce.getItem())
                || (ricePanicle && stack.is(ModItems.RICE.get()))).findFirst().orElse(ItemStack.EMPTY);
        if (harvested.isEmpty() || !ChefProgress.harvest(player, harvested)) return drops;
        var extra = new ArrayList<>(drops);
        extra.add(harvested.copyWithCount(1));
        return extra;
    }
}
