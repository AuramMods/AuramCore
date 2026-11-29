package art.arcane.auram.client.adapt;

import art.arcane.adapt.client.AdaptClient;
import art.arcane.adapt.client.view.CatalogIndex;
import art.arcane.adapt.client.view.CatalogView;
import art.arcane.adapt.client.view.PlayerView;
import art.arcane.adapt.client.view.PreferenceOwner;
import art.arcane.auram.compat.adapt.InsightRanks;

public final class InsightVisibility {
    private static final String DISCOVERY = "adapt:discovery";

    private static PlayerView lastPlayer;
    private static CatalogView lastCatalog;
    private static int lastRank;

    private InsightVisibility() {}

    public static int rank() {
        AdaptClient client = AdaptClient.instance();
        var state = client == null ? null : client.net().state();
        PlayerView player = state == null ? null : state.player();
        CatalogView catalog = state == null ? null : state.catalog();
        if (player != lastPlayer || catalog != lastCatalog) {
            lastPlayer = player;
            lastCatalog = catalog;
            lastRank = rank(player, catalog);
        }
        return lastRank;
    }

    static int rank(PlayerView player, CatalogView catalog) {
        int rank = CatalogIndex.level(player, InsightRanks.INSIGHT);
        if (rank == 0 || catalog == null) return 0;

        for (var preference : player.preferences()) {
            var key = preference.key();
            if (key.preferenceId().equals("enabled") && preference.value().equals("OFF")
                    && (key.owner() == PreferenceOwner.ADAPTATION && key.ownerId().equals(InsightRanks.INSIGHT)
                    || key.owner() == PreferenceOwner.SKILL && key.ownerId().equals(DISCOVERY))) {
                return 0;
            }
        }

        return catalog.skills().stream()
                .filter(skill -> skill.id().equals(DISCOVERY) && skill.enabled())
                .flatMap(skill -> skill.adaptations().stream())
                .anyMatch(adaptation -> adaptation.id().equals(InsightRanks.INSIGHT) && adaptation.enabled()) ? rank : 0;
    }
}
