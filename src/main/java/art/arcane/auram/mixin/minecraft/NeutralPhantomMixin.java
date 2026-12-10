package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.phantom.PhantomRetaliationGoal;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.Level;

@Mixin(Phantom.class)
abstract class NeutralPhantomMixin {
    // The first three registrations control flight. The target selector is registered last.
    @ModifyArg(method = "registerGoals", at = @At(value = "INVOKE", ordinal = 3,
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;addGoal(ILnet/minecraft/world/entity/ai/goal/Goal;)V"), index = 1)
    private Goal auram$retaliateOnly(Goal original) {
        return new PhantomRetaliationGoal((Phantom) (Object) this);
    }

    @Inject(method = {"getAmbientSound", "getHurtSound", "getDeathSound"}, at = @At("HEAD"), cancellable = true)
    private void auram$quietPhantom(CallbackInfoReturnable<SoundEvent> cir) {
        cir.setReturnValue(null);
    }

    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;playLocalSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZ)V"))
    private boolean auram$muteWingbeats(Level level, double x, double y, double z, SoundEvent sound,
                                        SoundSource source, float volume, float pitch, boolean delay) {
        return false;
    }

    @Inject(method = "shouldDespawnInPeaceful", at = @At("HEAD"), cancellable = true)
    private void auram$allowPeacefulPopulation(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
