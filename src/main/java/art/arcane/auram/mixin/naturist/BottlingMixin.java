package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "de.ellpeck.naturesaura.items.ItemAuraBottle$EventHandler")
abstract class BottlingMixin {
    @WrapOperation(method = "onRightClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;addItem(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean auram$keptBottle(Player player, ItemStack bottle, Operation<Boolean> original) {
        var result = bottle.copy();
        boolean accepted = original.call(player, bottle);
        if (accepted) NaturistProgress.bottled(player, result);
        return accepted;
    }

    @WrapOperation(method = "onRightClick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$droppedBottle(Level level, Entity entity, Operation<Boolean> original,
                                       PlayerInteractEvent.RightClickItem event) {
        boolean accepted = original.call(level, entity);
        if (accepted && entity instanceof ItemEntity item) NaturistProgress.bottled(event.getEntity(), item.getItem());
        return accepted;
    }
}
