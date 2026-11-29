package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.joefoxe.hexerei.client.renderer.entity.custom.OwlEntity;
import net.joefoxe.hexerei.util.message.SendOwlCourierPacket;
import net.minecraft.core.GlobalPos;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Supplier;

@Mixin(value = SendOwlCourierPacket.class, remap = false)
abstract class OwlCourierMixin {
    @WrapOperation(method = "lambda$consume$0", at = @At(value = "INVOKE",
            target = "Lnet/joefoxe/hexerei/client/renderer/entity/custom/OwlEntity$MessagingController;start(Lnet/minecraft/core/GlobalPos;)V"))
    private static void wicken$dispatch(OwlEntity.MessagingController controller, GlobalPos origin, Operation<Void> original,
                                        Supplier<NetworkEvent.Context> context, @Local OwlEntity owl) {
        original.call(controller, origin);
        var sender = context.get().getSender();
        if (sender != null && owl.isTame() && owl.isOwnedBy(sender) && !controller.getMessageStack().isEmpty()) {
            WickenProgress.work(sender, "owl/dispatch", 16, "courier", 1, 14);
            WickenProgress.product(sender, "post", controller.getMessageStack(), 6);
        }
    }
}
