package art.arcane.auram.mixin.druid;

import art.arcane.auram.compat.rootsclassic.DruidProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import elucent.rootsclassic.component.ComponentBase;
import elucent.rootsclassic.component.EnumCastType;
import elucent.rootsclassic.item.CrystalStaffItem;
import elucent.rootsclassic.item.StaffItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({StaffItem.class, CrystalStaffItem.class})
abstract class StaffCastMixin {
    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE", remap = false, target =
            "Lelucent/rootsclassic/component/ComponentBase;doEffect(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lelucent/rootsclassic/component/EnumCastType;DDDDDD)V"))
    private void auram$completedCast(ComponentBase spell, Level level, Entity caster, EnumCastType type,
                                     double x, double y, double z, double power, double efficiency, double size,
                                     Operation<Void> original, ItemStack staff) {
        original.call(spell, level, caster, type, x, y, z, power, efficiency, size);
        DruidProgress.cast(caster, staff, spell, efficiency);
    }
}
