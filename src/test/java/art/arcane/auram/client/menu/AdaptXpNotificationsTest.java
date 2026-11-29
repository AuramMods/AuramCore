package art.arcane.auram.client.menu;

import art.arcane.adapt.client.hud.HudClock;
import art.arcane.adapt.client.hud.HudModel;
import art.arcane.adapt.client.protocol.ServerFrame;
import art.arcane.adapt.client.protocol.ToastKind;
import art.arcane.adapt.client.view.IconRef;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AdaptXpNotificationsTest {
    @Test
    public void replayUsesCurrentProgressAndStartsTheNativeNotificationClock() {
        var clock = new TestClock();
        var model = new HudModel(clock);
        var held = new AdaptXpNotifications();
        var first = new ServerFrame.XpEarned("auram:elven", 3, 30, 1, 0.4);
        var second = new ServerFrame.XpEarned("auram:elven", 5, 35, 2, 0.1);
        model.xp(first);
        held.holdXp(first);
        model.xp(second);
        held.holdXp(second);
        model.xp(new ServerFrame.XpEarned("auram:elven", 0, 41, 2, 0.25));
        held.holdLevelUp(new ServerFrame.Toast(ToastKind.LEVEL_UP, IconRef.item("minecraft:book"),
                "Level up", "Elven", "auram:elven"));

        long resume = clock.advance(60_000);
        model.expire(resume);
        assertTrue(model.xpLines().isEmpty());
        assertEquals(0, model.toasts().queuedCount());
        assertTrue(held.pending());
        held.replay(model, resume);

        var line = model.xpLines().get(0);
        assertEquals(8, line.amount(), 0);
        assertEquals(2, line.level());
        assertEquals(0.25, line.progress(), 0);
        assertEquals(resume, line.createdAt());
        assertEquals(41, model.skillState("auram:elven").xp(), 0);
        assertEquals(1, model.toasts().queuedCount());
        assertFalse(held.pending());
    }

    @Test
    public void distinctSkillsGetSeparateDisplayTimeAndSessionResetDropsTheBacklog() {
        var clock = new TestClock();
        var model = new HudModel(clock);
        var first = new ServerFrame.XpEarned("auram:elven", 3, 30, 1, 0.4);
        var second = new ServerFrame.XpEarned("auram:thaumaturge", 5, 35, 2, 0.1);
        model.xp(first);
        model.xp(second);
        var held = new AdaptXpNotifications();
        held.holdXp(first);
        held.holdXp(second);

        long resume = clock.advance(60_000);
        model.expire(resume);
        held.replay(model, resume);
        assertEquals("auram:elven", model.xpLines().get(0).skillId());
        held.replay(model, clock.advance(100));
        assertEquals(1, model.xpLines().size());
        assertTrue(held.pending());

        held.replay(model, clock.advance(1500));
        assertEquals("auram:thaumaturge", model.xpLines().get(0).skillId());
        assertFalse(held.pending());

        held.holdXp(first);
        held.reset();
        held.replay(model, clock.advance(60_000));
        assertEquals(2, model.xpLines().size());
        assertFalse(held.pending());
    }

    private static final class TestClock implements HudClock {
        private long time = 1000;

        @Override public long millis() { return time; }
        @Override public long epochMillis() { return time; }

        long advance(long delta) {
            time += delta;
            return time;
        }
    }
}
