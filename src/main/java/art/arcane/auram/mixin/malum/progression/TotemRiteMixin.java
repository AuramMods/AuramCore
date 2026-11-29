package art.arcane.auram.mixin.malum.progression;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.compat.malum.MalumProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.sammy.malum.common.block.curiosities.totem.TotemBaseBlockEntity;
import com.sammy.malum.common.spiritrite.TotemicRiteType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(value = TotemBaseBlockEntity.class, remap = false)
public class TotemRiteMixin {
    @Unique private UUID auram$invoker;

    @Inject(method = "onUse", at = @At("RETURN"))
    private void auram$captureInvocation(Player actor, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        var totem = (TotemBaseBlockEntity) (Object) this;
        if (!cir.getReturnValue().consumesAction()) return;
        if (totem.getLevel() instanceof ServerLevel) {
            auram$invoker = totem.state == TotemBaseBlockEntity.TotemRiteState.ASSEMBLING
                    && actor instanceof ServerPlayer player && GameplaySkillXp.eligible(player) ? player.getUUID() : null;
            if (auram$invoker != null) MalumProgress.contraption(actor);
        }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/sammy/malum/common/spiritrite/TotemicRiteType;executeRite(Lcom/sammy/malum/common/block/curiosities/totem/TotemBaseBlockEntity;)V"))
    private void auram$recordRite(TotemicRiteType rite, TotemBaseBlockEntity totem, Operation<Void> original) {
        original.call(rite, totem);
        if (auram$invoker != null && totem.getLevel() instanceof ServerLevel level
                && level.getEntity(auram$invoker) instanceof ServerPlayer player) {
            MalumProgress.performed(player, totem.isSoulwood
                    ? MalumProgress.Fieldwork.ELDRITCH_RITE : MalumProgress.Fieldwork.RITE);
        }
        auram$invoker = null;
    }
}
