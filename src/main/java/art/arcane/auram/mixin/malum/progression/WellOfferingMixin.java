package art.arcane.auram.mixin.malum.progression;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.compat.malum.MalumProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.sammy.malum.common.block.curiosities.weeping_well.VoidConduitBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@Mixin(value = VoidConduitBlockEntity.class, remap = false)
public class WellOfferingMixin {
    @Unique private final Map<ItemStack, UUID> auram$offerers = new WeakHashMap<>();

    @WrapOperation(method = "eatItems", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private boolean auram$recordOffering(List<ItemStack> queue, Object value, Operation<Boolean> original, @Local ItemEntity dropped) {
        boolean queued = original.call(queue, value);
        if (queued && value instanceof ItemStack stack && dropped.getOwner() instanceof ServerPlayer player
                && GameplaySkillXp.eligible(player)) {
            auram$offerers.put(stack, player.getUUID());
        }
        return queued;
    }

    @WrapOperation(method = "spitOutItem", at = @At(value = "INVOKE", ordinal = 0, remap = true,
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$recordExchange(Level level, Entity output, Operation<Boolean> original,
                                         @Local(argsOnly = true) ItemStack offering) {
        boolean spawned = original.call(level, output);
        if (spawned && level instanceof ServerLevel server && output instanceof ItemEntity item) {
            var thrower = auram$offerers.remove(offering);
            if (thrower != null && server.getEntity(thrower) instanceof ServerPlayer player) {
                MalumProgress.completed(player, MalumProgress.Fieldwork.WELL, item.getItem());
            }
        }
        return spawned;
    }
}
