package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.protocol.ServerFrame;
import art.arcane.adapt.engine.notification.Notifier;
import art.arcane.auram.compat.adapt.AdaptXpProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Notifier.class, remap = false)
abstract class AdaptXpTickerProgressMixin {
    @WrapOperation(method = "sendXpEarned", at = @At(value = "NEW",
            target = "(Ljava/lang/String;DDID)Lart/arcane/adapt/client/protocol/ServerFrame$XpEarned;"))
    private ServerFrame.XpEarned auram$fillTickerProgress(String skill, double gainedXp, double totalXp,
                                                        int level, double reported, Operation<ServerFrame.XpEarned> create) {
        return create.call(skill, gainedXp, totalXp, level, AdaptXpProgress.displayFraction(totalXp, level, reported));
    }
}
