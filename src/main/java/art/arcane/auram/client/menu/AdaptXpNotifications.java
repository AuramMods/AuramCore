package art.arcane.auram.client.menu;

import art.arcane.adapt.client.hud.HudModel;
import art.arcane.adapt.client.protocol.ServerFrame;
import art.arcane.auram.compat.adapt.AdaptKnowledgeNetwork.Gain;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Queue;
import java.util.function.Consumer;

public final class AdaptXpNotifications {
    private static final long XP_REPLAY_INTERVAL_MILLIS = 750;
    private final Map<String, Pending> bySkill = new LinkedHashMap<>();
    private final Queue<ServerFrame.Toast> levelUps = new ArrayDeque<>();
    private long nextXpAt;

    public void holdXp(ServerFrame.XpEarned xp) {
        var pending = bySkill.computeIfAbsent(xp.skillId(), ignored -> new Pending());
        pending.xp += xp.amount();
    }

    public void holdKnowledge(Gain gain) {
        var pending = bySkill.computeIfAbsent(gain.skill(), ignored -> new Pending());
        long existing = pending.knowledge == null ? 0 : pending.knowledge.amount();
        long amount = existing + Math.min(gain.amount(), Long.MAX_VALUE - existing);
        pending.knowledge = new Gain(gain.skill(), amount, gain.level(), gain.progress());
    }

    public void holdLevelUp(ServerFrame.Toast toast) {
        levelUps.add(toast);
    }

    public boolean pending() {
        return !bySkill.isEmpty() || !levelUps.isEmpty();
    }

    public void replay(HudModel model, long now, Consumer<Gain> showKnowledge) {
        if (!levelUps.isEmpty() && model.toasts().queuedCount() == 0) {
            model.toast(levelUps.remove());
        }

        if (bySkill.isEmpty() || now < nextXpAt) return;
        var entries = bySkill.entrySet().iterator();
        var entry = entries.next();
        String skillId = entry.getKey();
        var pending = entry.getValue();
        entries.remove();
        var state = model.skillState(skillId);
        if (pending.xp != 0 && state != null) {
            // Progress was applied when XP arrived. Read it again so newer snapshots win.
            model.xp(new ServerFrame.XpEarned(skillId, pending.xp, state.xp(), state.level(), state.progress()));
        }
        if (pending.knowledge != null) showKnowledge.accept(pending.knowledge);
        // Spread out a multi-skill backlog so lines remain readable with a short HUD stack.
        nextXpAt = bySkill.isEmpty() ? 0 : now + XP_REPLAY_INTERVAL_MILLIS;
    }

    private static final class Pending {
        private double xp;
        private Gain knowledge;
    }

    public void reset() {
        bySkill.clear();
        levelUps.clear();
        nextXpAt = 0;
    }
}
