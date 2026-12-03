package art.arcane.auram.client.settings;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static art.arcane.auram.client.settings.SoundEditFlow.Choice.APPLY;
import static art.arcane.auram.client.settings.SoundEditFlow.Choice.CANCEL;
import static art.arcane.auram.client.settings.SoundEditFlow.Choice.DISCARD;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SoundEditFlowTest {
    private final SoundDraft<Integer> volume = new SoundDraft<>(40);
    private final List<String> actions = new ArrayList<>();
    private boolean saveFails;
    private final SoundEditFlow flow = new SoundEditFlow(volume::changed, this::save, volume::discard);

    @Test
    public void unchangedOrRevertedEditsLeaveWithoutPromptingOrSaving() {
        volume.set(60);
        assertTrue(volume.changed());
        volume.set(40);
        leave();
        assertFalse(flow.prompting());
        assertEquals(List.of("leave"), actions);
    }

    @Test
    public void applyInPlaceEstablishesANewDiscardBaseline() {
        volume.set(60);
        save();
        assertFalse(volume.changed());
        assertEquals(List.of("save"), actions);

        volume.set(20);
        leave();
        flow.resolve(DISCARD);
        assertEquals(Integer.valueOf(60), volume.value());
        assertEquals(List.of("save", "leave"), actions);
    }

    @Test
    public void cancelRetainsTheDraftAndDropsTheDestination() {
        volume.set(60);
        leave();
        assertTrue(flow.prompting());
        flow.resolve(CANCEL);
        assertFalse(flow.prompting());
        assertTrue(volume.changed());
        assertEquals(Integer.valueOf(60), volume.value());
        assertEquals(List.of(), actions);

        flow.leave(() -> actions.add("different tab"));
        flow.resolve(DISCARD);
        assertFalse(volume.changed());
        assertEquals(Integer.valueOf(40), volume.value());
        assertEquals(List.of("different tab"), actions);
    }

    @Test
    public void applyAndLeaveWaitsForASuccessfulSave() {
        volume.set(60);
        leave();
        flow.leave(() -> actions.add("ignore while prompting"));
        saveFails = true;
        flow.resolve(APPLY);
        assertTrue(flow.prompting());
        assertTrue(volume.changed());
        assertEquals(List.of(), actions);

        saveFails = false;
        flow.resolve(APPLY);
        assertFalse(flow.prompting());
        assertFalse(volume.changed());
        assertEquals(List.of("save", "leave"), actions);
    }

    @Test
    public void specificRuleChangesTrackVolumeAndTogglesTogether() {
        var saved = new DynamicSoundSettings.Values(100, false, false, true);
        var rule = new SoundDraft<>(saved);
        rule.set(rule.value().withBlock(true).withCull(true).withVolume(30));
        assertTrue(rule.changed());
        rule.set(rule.value().withBlock(false).withVolume(100));
        assertTrue(rule.changed());
        rule.set(rule.value().withCull(false));
        assertFalse(rule.changed());
        assertEquals(saved, rule.value());
    }

    private void leave() { flow.leave(() -> actions.add("leave")); }

    private boolean save() {
        if (saveFails) return false;
        actions.add("save");
        volume.applied();
        return true;
    }
}
