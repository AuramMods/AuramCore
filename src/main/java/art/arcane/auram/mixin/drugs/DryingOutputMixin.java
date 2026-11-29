package art.arcane.auram.mixin.drugs;

import art.arcane.auram.compat.drugs.DrugsProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "ivorius.psychedelicraft.screen.DryingTableMenu$ResultSlot")
abstract class DryingOutputMixin {
    @WrapOperation(method = "onTake", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"))
    private void auram$finishedBatch(ServerLevel level, Vec3 position, int count, Operation<Void> original,
                                     Player player, ItemStack stack) {
        int bonus = DrugsProgress.dryingBonus(player, count);
        original.call(level, position, count + bonus);
        DrugsProgress.dried(player, stack, count);
    }
}
