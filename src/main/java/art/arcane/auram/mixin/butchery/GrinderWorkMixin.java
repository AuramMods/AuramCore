package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.butchery.ButcherWorkshop;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.mcreator.butchery.procedures.MeatgrinderrecipeprocedureProcedure;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MeatgrinderrecipeprocedureProcedure.class, remap = false)
abstract class GrinderWorkMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/nbt/CompoundTag;putDouble(Ljava/lang/String;D)V", remap = true))
    private static void auram$advancePaidRecipe(CompoundTag tag, String key, double progress,
                                                Operation<Void> original, LevelAccessor world, double x, double y, double z) {
        if (progress > 0 && "craftingProgress".equals(key)) {
            progress = ButcherWorkshop.grinderProgress(world, BlockPos.containing(x, y, z), progress);
        }
        original.call(tag, key, progress);
    }
}
