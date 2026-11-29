package art.arcane.auram.mixin.malum.progression;

import art.arcane.auram.compat.malum.MalumAdaptations;
import art.arcane.auram.compat.malum.MalumProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.sammy.malum.common.block.curiosities.runic_workbench.RunicWorkbenchBlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RunicWorkbenchBlockEntity.class, remap = false)
public class RunicWorkbenchMixin {
    @WrapOperation(method = "onUse", at = @At(value = "INVOKE", ordinal = 1, remap = true,
            target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private void auram$secondaryCost(ItemStack stack, int count, Operation<Void> original, Player actor) {
        original.call(stack, actor instanceof ServerPlayer player ? MalumAdaptations.secondaryCost(player, count) : count);
    }

    @WrapOperation(method = "onUse", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$recordRunework(Level level, Entity output, Operation<Boolean> original, Player actor) {
        boolean spawned = original.call(level, output);
        if (spawned && actor instanceof ServerPlayer player && output instanceof ItemEntity item) {
            MalumProgress.completed(player, MalumProgress.Fieldwork.RUNEWORK, item.getItem());
        }
        return spawned;
    }
}
