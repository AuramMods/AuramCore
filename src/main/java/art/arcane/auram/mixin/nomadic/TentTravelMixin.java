package art.arcane.auram.mixin.nomadic;

import art.arcane.auram.compat.nomadictents.NomadicProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import nomadictents.block.TentDoorBlock;
import nomadictents.tileentity.TentDoorBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TentDoorBlockEntity.class)
abstract class TentTravelMixin {
    @WrapMethod(method = "onEnter", remap = false)
    private void auram$travel(Entity traveler, Operation<Void> original) {
        if (!(traveler instanceof ServerPlayer player) || !NomadicProgress.eligible(player)) {
            original.call(traveler);
            return;
        }
        ServerLevel source = player.serverLevel();
        var door = (TentDoorBlockEntity) (Object) this;
        original.call(traveler);
        NomadicProgress.traveled(player, source, door.getBlockPos(), door.getTent());
    }

    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;spawnAtLocation(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/entity/item/ItemEntity;",
            ordinal = 1))
    private ItemEntity auram$packed(Player actor, ItemStack packed, Operation<ItemEntity> original,
                                    BlockState state, Level level, BlockPos pos, Player caller, InteractionHand hand) {
        ItemEntity result = original.call(actor, packed);
        if (result != null && actor instanceof ServerPlayer player && NomadicProgress.eligible(player)
                && level instanceof ServerLevel world && !(world.getBlockState(pos).getBlock() instanceof TentDoorBlock)) {
            var door = (TentDoorBlockEntity) (Object) this;
            NomadicProgress.packed(player, world, pos, door.getTent());
        }
        return result;
    }
}
