package art.arcane.auram.mixin.bloodmagic;

import art.arcane.auram.compat.bloodmagic.BloodMagicAdaptations;
import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import wayoftime.bloodmagic.altar.IBloodAltar;
import wayoftime.bloodmagic.util.helper.PlayerSacrificeHelper;

@Mixin(value = PlayerSacrificeHelper.class, remap = false)
abstract class PlayerOfferingMixin {
    @WrapOperation(method = "findAndFillAltar", at = @At(value = "INVOKE",
            target = "Lwayoftime/bloodmagic/altar/IBloodAltar;sacrificialDaggerCall(IZ)V"))
    private static void auram$normalOffering(IBloodAltar altar, int amount, boolean mobOffering,
                                             Operation<Void> original, @Local(argsOnly = true) LivingEntity entity) {
        auram$offer(altar, amount, mobOffering, original, !mobOffering && entity instanceof ServerPlayer player ? player : null);
    }

    @WrapOperation(method = "sacrificePlayerHealth", at = @At(value = "INVOKE",
            target = "Lwayoftime/bloodmagic/altar/IBloodAltar;sacrificialDaggerCall(IZ)V"))
    private static void auram$incenseOffering(IBloodAltar altar, int amount, boolean mobOffering,
                                              Operation<Void> original, @Local(argsOnly = true) Player entity) {
        auram$offer(altar, amount, mobOffering, original, entity instanceof ServerPlayer player ? player : null);
    }

    private static void auram$offer(IBloodAltar altar, int amount, boolean mobOffering,
                                    Operation<Void> original, ServerPlayer player) {
        int before = altar.getCurrentBlood();
        original.call(altar, BloodMagicAdaptations.offering(player, amount), mobOffering);
        BloodMagicProgress.filledAltar(player, altar, before);
    }
}
