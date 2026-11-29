package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedAdaptations;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.item.AthameItem", remap = false)
abstract class AthameWorkMixin {
    @ModifyExpressionValue(method = "m_6225_", at = @At(value = "CONSTANT", args = "floatValue=0.6666667"))
    private float auram$barkRecovery(float chance, @Local(argsOnly = true) UseOnContext use) {
        if (!(use.getPlayer() instanceof ServerPlayer player)) return chance;
        float improved = WickedAdaptations.barkChance(player, chance);
        WickedProgress.work(player, "hedge/strip", 8, 1, 24);
        return improved;
    }
}
