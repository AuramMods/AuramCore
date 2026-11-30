package art.arcane.auram.mixin.druid;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import elucent.rootsclassic.mutation.mutations.MutagenRadiantDaisyRecipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MutagenRadiantDaisyRecipe.class)
abstract class RadiantDaisyMixin {
    @WrapOperation(method = "matches", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getDayTime()J"))
    private long auram$recurringNoon(Level level, Operation<Long> original) {
        return Math.floorMod(original.call(level), 24000L);
    }
}
