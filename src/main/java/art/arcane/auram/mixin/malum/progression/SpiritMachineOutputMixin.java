package art.arcane.auram.mixin.malum.progression;

import art.arcane.auram.compat.malum.MalumProgress;
import art.arcane.auram.compat.malum.MalumWorkstation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.sammy.malum.common.block.curiosities.spirit_altar.SpiritAltarBlockEntity;
import com.sammy.malum.common.block.curiosities.spirit_crucible.SpiritCrucibleCoreBlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import team.lodestar.lodestone.systems.blockentity.LodestoneBlockEntityInventory;

@Mixin(value = { SpiritAltarBlockEntity.class, SpiritCrucibleCoreBlockEntity.class }, remap = false)
public class SpiritMachineOutputMixin {
    @Shadow(remap = false) public LodestoneBlockEntityInventory inventory;

    @Inject(method = "craft", at = @At("HEAD"))
    private void auram$readSupplier(CallbackInfo ci, @Share("actor") LocalRef<ServerPlayer> actor) {
        var self = (BlockEntity) (Object) this;
        actor.set(((MalumWorkstation) self).auram$workInput().owner(self.getLevel(), inventory.getStackInSlot(0)));
    }

    @WrapOperation(method = "craft", at = @At(value = "INVOKE", ordinal = 0, remap = true,
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$recordOutput(Level level, Entity result, Operation<Boolean> original,
                                       @Share("actor") LocalRef<ServerPlayer> actor) {
        boolean spawned = original.call(level, result);
        if (spawned && actor.get() != null && result instanceof ItemEntity item) {
            var activity = (Object) this instanceof SpiritAltarBlockEntity
                    ? MalumProgress.Fieldwork.INFUSION : MalumProgress.Fieldwork.FOCUSING;
            MalumProgress.completed(actor.get(), activity, item.getItem());
        }
        return spawned;
    }
}
