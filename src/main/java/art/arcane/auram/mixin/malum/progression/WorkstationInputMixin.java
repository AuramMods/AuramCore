package art.arcane.auram.mixin.malum.progression;

import art.arcane.auram.compat.malum.MalumProgress;
import art.arcane.auram.compat.malum.MalumWorkInput;
import art.arcane.auram.compat.malum.MalumWorkstation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.sammy.malum.common.block.curiosities.spirit_altar.SpiritAltarBlockEntity;
import com.sammy.malum.common.block.curiosities.spirit_crucible.SpiritCrucibleCoreBlockEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import team.lodestar.lodestone.systems.blockentity.LodestoneBlockEntityInventory;

@Mixin(value = { SpiritAltarBlockEntity.class, SpiritCrucibleCoreBlockEntity.class }, remap = false)
public class WorkstationInputMixin implements MalumWorkstation {
    @Shadow(remap = false) public LodestoneBlockEntityInventory inventory;
    @Unique private final MalumWorkInput auram$input = new MalumWorkInput();

    @Override
    public MalumWorkInput auram$workInput() {
        return auram$input;
    }

    @WrapOperation(method = "onUse", at = @At(value = "INVOKE",
            target = "Lteam/lodestar/lodestone/systems/blockentity/LodestoneBlockEntityInventory;interact(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack auram$captureManualInput(LodestoneBlockEntityInventory slot, Level level, Player actor,
                                                InteractionHand hand, Operation<ItemStack> original) {
        if (level.isClientSide) return original.call(slot, level, actor, hand);
        var before = slot.getStackInSlot(0);
        int beforeCount = before.getCount();
        var held = actor.getItemInHand(hand).copy();
        var result = original.call(slot, level, actor, hand);
        var after = slot.getStackInSlot(0);
        if (slot == inventory) auram$input.update(actor, before, beforeCount, after);
        if (!result.isEmpty() || before != after || beforeCount != after.getCount()
                || !ItemStack.matches(held, actor.getItemInHand(hand))) {
            MalumProgress.contraption(actor);
        }
        return result;
    }
}
