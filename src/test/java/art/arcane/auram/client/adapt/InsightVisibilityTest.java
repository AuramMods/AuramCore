package art.arcane.auram.client.adapt;

import art.arcane.adapt.api.insight.InsightKind;
import art.arcane.adapt.client.view.AdaptationView;
import art.arcane.adapt.client.view.CatalogView;
import art.arcane.adapt.client.view.IconRef;
import art.arcane.adapt.client.view.PlayerAccess;
import art.arcane.adapt.client.view.PlayerHeader;
import art.arcane.adapt.client.view.PlayerView;
import art.arcane.adapt.client.view.PreferenceKey;
import art.arcane.adapt.client.view.PreferenceOwner;
import art.arcane.adapt.client.view.PreferenceValue;
import art.arcane.adapt.client.view.PreferenceView;
import art.arcane.adapt.client.view.SkillView;
import art.arcane.auram.compat.adapt.InsightRanks;
import art.arcane.auram.compat.adapt.OverlayPreference;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class InsightVisibilityTest {
    private static final String DISCOVERY = "adapt:discovery";
    private static final IconRef ICON = IconRef.item("minecraft:spyglass");

    @Test
    public void readsTheAdaptationRankFromTheSyncedPlayer() {
        CatalogView catalog = catalog(true, true);
        assertEquals(0, InsightVisibility.rank(null, catalog));
        for (int rank = 0; rank <= 5; rank++) {
            assertEquals(rank, InsightVisibility.rank(player(rank), catalog));
        }
    }

    @Test
    public void hidesDetailsWhenTheSkillOrAdaptationIsDisabled() {
        CatalogView enabled = catalog(true, true);
        assertEquals(0, InsightVisibility.rank(player(3), catalog(false, true)));
        assertEquals(0, InsightVisibility.rank(player(3), catalog(true, false)));
        assertEquals(0, InsightVisibility.rank(player(3, off(PreferenceOwner.SKILL, DISCOVERY)), enabled));
        assertEquals(0, InsightVisibility.rank(player(3, off(PreferenceOwner.ADAPTATION, InsightRanks.INSIGHT)), enabled));
        assertEquals(3, InsightVisibility.rank(player(3, off(PreferenceOwner.SKILL, "adapt:agility")), enabled));
    }

    @Test
    public void jadeAndRadarUnlockAtDistinctRanksOrInCreative() {
        for (int rank = 0; rank <= 5; rank++) {
            assertEquals(rank >= 1, InsightVisibility.permits(false, rank, InsightRanks.JADE));
            assertEquals(rank >= 5, InsightVisibility.permits(false, rank, InsightRanks.WEATHER_RADAR));
        }
        assertTrue(InsightVisibility.permits(true, 0, InsightRanks.JADE));
        assertTrue(InsightVisibility.permits(true, 0, InsightRanks.DETAILS));
        assertTrue(InsightVisibility.permits(true, 0, InsightRanks.WEATHER_RADAR));
    }

    @Test
    public void showsTheOverlaySwitchesAtTheirUnlockRanks() {
        var enabled = new PreferenceView("enabled", "", "ON", List.of(), true);
        var jade = new PreferenceView(OverlayPreference.JADE.id, "", "ON", List.of(), true);
        var weather = new PreferenceView(OverlayPreference.WEATHER_RADAR.id, "", "ON", List.of(), true);
        var flux = new PreferenceView(OverlayPreference.FLUX_RADAR.id, "", "ON", List.of(), true);
        var insightControls = List.of(enabled, jade, weather);
        assertEquals(List.of(enabled), InsightVisibility.visibleOverlayControls(InsightRanks.INSIGHT, 0, insightControls));
        assertEquals(List.of(enabled, jade), InsightVisibility.visibleOverlayControls(InsightRanks.INSIGHT, 1, insightControls));
        assertEquals(List.of(enabled, jade), InsightVisibility.visibleOverlayControls(InsightRanks.INSIGHT, 4, insightControls));
        assertEquals(insightControls, InsightVisibility.visibleOverlayControls(InsightRanks.INSIGHT, 5, insightControls));

        var fluxControls = List.of(enabled, flux);
        String sense = OverlayPreference.FLUX_RADAR.adaptationId;
        assertEquals(List.of(enabled), InsightVisibility.visibleOverlayControls(sense, 1, fluxControls));
        assertEquals(fluxControls, InsightVisibility.visibleOverlayControls(sense, 2, fluxControls));
        assertEquals(fluxControls, InsightVisibility.visibleOverlayControls("auram:other", 0, fluxControls));
    }

    @Test
    public void onlyDisablesTheOverlayNamedByAnEffectiveAdaptationPreference() {
        var jade = new PreferenceKey(PreferenceOwner.ADAPTATION, InsightRanks.INSIGHT, OverlayPreference.JADE.id);
        var flux = new PreferenceKey(PreferenceOwner.ADAPTATION, OverlayPreference.FLUX_RADAR.adaptationId,
                OverlayPreference.FLUX_RADAR.id);
        var wrongOwner = new PreferenceKey(PreferenceOwner.SKILL, InsightRanks.INSIGHT, OverlayPreference.WEATHER_RADAR.id);
        assertEquals(Set.of(), InsightVisibility.disabledOverlays(player(5)));
        assertEquals(Set.of(OverlayPreference.JADE, OverlayPreference.FLUX_RADAR),
                InsightVisibility.disabledOverlays(player(5, new PreferenceValue(jade, "OFF"),
                        new PreferenceValue(flux, "OFF"), new PreferenceValue(wrongOwner, "OFF"))));
        assertEquals(Set.of(), InsightVisibility.disabledOverlays(player(5, new PreferenceValue(jade, "ON"))));
    }

    @Test
    public void compactBarsRespectOnlyInsightsOwnTargetPreferences() {
        var hidePlayers = new PreferenceValue(
                new PreferenceKey(PreferenceOwner.ADAPTATION, InsightRanks.INSIGHT, "players"), "OFF");
        var otherHostileSetting = new PreferenceValue(
                new PreferenceKey(PreferenceOwner.ADAPTATION, "adapt:other", "hostile"), "OFF");
        assertEquals(Set.of(InsightKind.PASSIVE, InsightKind.HOSTILE),
                InsightVisibility.targets(player(1, hidePlayers, otherHostileSetting)));
        assertEquals(Set.of(InsightKind.values()), InsightVisibility.targets(player(1)));
        assertEquals(Set.of(), InsightVisibility.targets(null));
    }

    private static PreferenceValue off(PreferenceOwner owner, String id) {
        return new PreferenceValue(new PreferenceKey(owner, id, "enabled"), "OFF");
    }

    private static PlayerView player(int rank, PreferenceValue... preferences) {
        return new PlayerView(new PlayerHeader(0, 0, 0, 0, 0), List.of(),
                rank == 0 ? Map.of() : Map.of(InsightRanks.INSIGHT, rank), List.of(preferences), PlayerAccess.NONE);
    }

    private static CatalogView catalog(boolean skillEnabled, boolean insightEnabled) {
        var costs = List.of(1, 1, 1, 1, 1);
        var insight = new AdaptationView(InsightRanks.INSIGHT, DISCOVERY, "Insight", "", "", ICON, insightEnabled, 5,
                false, costs, costs, costs, List.of(), List.of(List.of(), List.of(), List.of(), List.of(), List.of()),
                List.of(), List.of());
        var discovery = new SkillView(DISCOVERY, "Discovery", "", ICON, 0, skillEnabled,
                List.of(), List.of(), List.of(insight));
        return new CatalogView(1, "en_US", List.of(discovery), List.of());
    }
}
