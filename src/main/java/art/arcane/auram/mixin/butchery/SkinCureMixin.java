package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.butchery.ButcherAdaptations;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.mcreator.butchery.procedures.ConvertingskinProcedure;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ConvertingskinProcedure.class, remap = false)
abstract class SkinCureMixin {
    @WrapOperation(method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V", at = @At(value = "INVOKE",
            target = "Lnet/mcreator/butchery/ButcheryMod;queueServerWork(ILjava/lang/Runnable;)V"))
    private static void auram$shortenCure(int delay, Runnable callback, Operation<Void> original,
                                          net.minecraftforge.eventbus.api.Event event, LevelAccessor world,
                                          double x, double y, double z, Entity actor) {
        if (actor instanceof LivingEntity worker) {
            delay = (int) ButcherAdaptations.reduced(delay, ButcherAdaptations.benefit(worker, ButcherAdaptations.Perk.CURE));
        }
        original.call(delay, callback);
    }
}
