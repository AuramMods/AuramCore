package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.hud.HudClock;
import art.arcane.adapt.client.hud.HudModel;
import art.arcane.adapt.client.hud.HudXpLine;
import art.arcane.adapt.client.protocol.ServerFrame;
import art.arcane.adapt.client.protocol.ToastKind;
import art.arcane.auram.client.adapt.AdaptKnowledgeHud;
import art.arcane.auram.client.menu.AdaptXpNotifications;
import art.arcane.auram.client.menu.AuramMenu;
import art.arcane.auram.compat.adapt.AdaptKnowledgeNetwork.Gain;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.List;

@Mixin(value = HudModel.class, remap = false)
abstract class AdaptXpNotificationsMixin implements AdaptKnowledgeHud.Receiver {
    @Shadow @Final private HudClock clock;
    @Shadow @Final private List<HudXpLine> xpLines;
    @Shadow @Final private ArrayDeque<HudXpLine> spareLines;
    @Shadow private long xpWindowMillis;
    @Shadow private boolean active;

    @Unique private final AdaptXpNotifications auram$deferredXp = new AdaptXpNotifications();

    @Override
    public void auram$receiveKnowledge(Gain gain) {
        if (AuramMenu.holdsXpNotifications()) {
            auram$deferredXp.holdKnowledge(gain);
        } else {
            auram$showKnowledge(gain);
        }
    }

    @Unique
    private void auram$showKnowledge(Gain gain) {
        active = true;
        long now = clock.millis();
        for (int i = 0; i < xpLines.size(); i++) {
            HudXpLine line = xpLines.get(i);
            if (!line.skillId().equals(gain.skill()) || now - line.updatedAt() >= xpWindowMillis) continue;
            ((AdaptKnowledgeHud.Row) (Object) line).auram$addKnowledge(gain.amount(), now);
            xpLines.add(0, xpLines.remove(i));
            return;
        }

        HudXpLine line = spareLines.isEmpty() ? new HudXpLine() : spareLines.pop();
        var row = (AdaptKnowledgeHud.Row) (Object) line;
        var state = ((HudModel) (Object) this).skillState(gain.skill());
        row.auram$startKnowledgeRow(gain.skill(), state == null ? gain.level() : state.level(),
                state == null ? gain.progress() : state.progress(), now);
        row.auram$addKnowledge(gain.amount(), now);
        xpLines.add(0, line);
        if (xpLines.size() > HudModel.MAX_XP_LINES) spareLines.push(xpLines.remove(xpLines.size() - 1));
    }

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
        if (client != null && client.player != null && client.level != null && client.screen == null && !AuramMenu.holdsXpNotifications()) {
            auram$deferredXp.replay((HudModel) (Object) this, now, this::auram$showKnowledge);
        }
    }

    @Inject(method = "reset", at = @At("HEAD"))
    private void auram$clearDeferredXp(CallbackInfo ci) {
        auram$deferredXp.reset();
    }
}
