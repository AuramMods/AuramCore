package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.hud.HudModel;
import art.arcane.adapt.client.protocol.ServerFrame;
import art.arcane.adapt.client.protocol.ToastKind;
import art.arcane.auram.client.menu.AdaptXpNotifications;
import art.arcane.auram.client.menu.AuramMenu;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HudModel.class, remap = false)
abstract class AdaptXpNotificationsMixin {
    @Unique private final AdaptXpNotifications auram$deferredXp = new AdaptXpNotifications();

    @Inject(method = "xp", at = @At(value = "FIELD",
            target = "Lart/arcane/adapt/client/hud/HudModel;xpLines:Ljava/util/List;",
            opcode = Opcodes.GETFIELD, ordinal = 0), cancellable = true)
    private void auram$holdXp(ServerFrame.XpEarned xp, CallbackInfo ci) {
        // Adapt has applied the skill update before it accesses the list of visual XP lines.
        if (!AuramMenu.holdsXpNotifications()) return;
        auram$deferredXp.holdXp(xp);
        ci.cancel();
    }

    @Inject(method = "toast", at = @At(value = "FIELD",
            target = "Lart/arcane/adapt/client/hud/HudModel;toasts:Lart/arcane/adapt/client/hud/HudToastQueue;",
            opcode = Opcodes.GETFIELD), cancellable = true)
    private void auram$holdLevelUp(ServerFrame.Toast toast, CallbackInfo ci) {
        if (toast.kind() != ToastKind.LEVEL_UP || !AuramMenu.holdsXpNotifications()) return;
        auram$deferredXp.holdLevelUp(toast);
        ci.cancel();
    }

    @Inject(method = "expire", at = @At("RETURN"))
    private void auram$showDeferredXp(long now, CallbackInfo ci) {
        // This runs in Adapt's HUD render path, after expired lines have been removed.
        if (!auram$deferredXp.pending()) return;
        var client = Minecraft.getInstance();
        if (client.player != null && client.level != null && client.screen == null && !AuramMenu.holdsXpNotifications()) {
            auram$deferredXp.replay((HudModel) (Object) this, now);
        }
    }

    @Inject(method = "reset", at = @At("HEAD"))
    private void auram$clearDeferredXp(CallbackInfo ci) {
        auram$deferredXp.reset();
    }
}
