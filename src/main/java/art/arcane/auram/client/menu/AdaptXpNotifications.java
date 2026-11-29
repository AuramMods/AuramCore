package art.arcane.auram.client.menu;

import art.arcane.adapt.client.hud.HudModel;
import art.arcane.adapt.client.protocol.ServerFrame;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Queue;

public final class AdaptXpNotifications {
    private static final long XP_REPLAY_INTERVAL_MILLIS = 750;
    private final Map<String, Double> xpBySkill = new LinkedHashMap<>();
    private final Queue<ServerFrame.Toast> levelUps = new ArrayDeque<>();
    private long nextXpAt;

    public void holdXp(ServerFrame.XpEarned xp) {
        xpBySkill.merge(xp.skillId(), xp.amount(), Double::sum);
    }

    public void holdLevelUp(ServerFrame.Toast toast) {
        levelUps.add(toast);
    }

    public boolean pending() {
        return !xpBySkill.isEmpty() || !levelUps.isEmpty();
    }

    public void replay(HudModel model, long now) {
        if (!levelUps.isEmpty() && model.toasts().queuedCount() == 0) {
            model.toast(levelUps.remove());
        }

        if (xpBySkill.isEmpty() || now < nextXpAt) return;
        var entries = xpBySkill.entrySet().iterator();
        var entry = entries.next();
        String skillId = entry.getKey();
        double amount = entry.getValue();
        entries.remove();
        var state = model.skillState(skillId);
        if (state != null) {
            // Progress was applied when XP arrived. Read it again so newer snapshots win.
            model.xp(new ServerFrame.XpEarned(skillId, amount, state.xp(), state.level(), state.progress()));
        }
        // Spread out a multi-skill backlog so lines remain readable with a short HUD stack.
        nextXpAt = xpBySkill.isEmpty() ? 0 : now + XP_REPLAY_INTERVAL_MILLIS;
    }

    public void reset() {
        xpBySkill.clear();
        levelUps.clear();
        nextXpAt = 0;
    }
}
