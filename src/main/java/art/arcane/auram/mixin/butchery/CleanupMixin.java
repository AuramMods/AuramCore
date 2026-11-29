package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.butchery.ButcherAdaptations;
import art.arcane.auram.compat.butchery.ButcherProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.mcreator.butchery.procedures.CleanbloodProcedure;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CleanbloodProcedure.class, remap = false)
abstract class CleanupMixin {
    @WrapOperation(method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/nbt/CompoundTag;putDouble(Ljava/lang/String;D)V", remap = true))
    private static void auram$retainWetness(CompoundTag tag, String key, double remainder, Operation<Void> original,
                                            Event event, LevelAccessor world, double x, double y, double z, Entity actor) {
        if (actor instanceof ServerPlayer player && ("spongeWetness".equals(key) || "ragWetness".equals(key))) {
            int chance = ButcherAdaptations.benefit(player, ButcherAdaptations.Perk.CLEANUP);
            if (chance > 0 && player.getRandom().nextInt(100) < chance) remainder = tag.getDouble(key);
            ButcherProgress.work(player, "work/clean", 13, 1, 16);
        }
        original.call(tag, key, remainder);
    }
}
