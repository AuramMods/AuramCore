package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenAdaptations;
import art.arcane.auram.compat.wicken.WickenProgress;
import art.arcane.auram.compat.wicken.WickenBrushWear;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.joefoxe.hexerei.client.renderer.entity.custom.BroomEntity;
import net.joefoxe.hexerei.util.HexereiTags;
import net.joefoxe.hexerei.util.message.BroomDamageBrushToServer;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Supplier;

@Mixin(value = BroomDamageBrushToServer.class, remap = false)
abstract class BroomBrushMixin {
    @WrapOperation(method = "lambda$consume$0", at = @At(value = "INVOKE",
            target = "Lnet/joefoxe/hexerei/client/renderer/entity/custom/BroomEntity;damageBrush()V"))
    private static void wicken$wear(BroomEntity broom, Operation<Void> original, Supplier<NetworkEvent.Context> context) {
        var pilot = context.get().getSender();
        var brush = broom.getModule(BroomEntity.BroomSlot.BRUSH);
        if (pilot == null || broom.getControllingPassenger() != pilot
                || !brush.is(HexereiTags.Items.BROOM_BRUSH) || !brush.isDamageableItem()) {
            original.call(broom);
            return;
        }
        int benefit = WickenAdaptations.benefit(pilot, WickenAdaptations.Perk.BRUSH);
        if (benefit > 0 && pilot.getRandom().nextInt(100) < benefit) {
            WickenBrushWear.preserve(brush, () -> original.call(broom));
        } else {
            original.call(broom);
        }
        WickenProgress.work(pilot, "broom/wear", 14, "flight", 1, 14);
        WickenProgress.work(pilot, "flight/" + broom.getBroomType().name(), 8, "flight", 0, 0);
    }
}
