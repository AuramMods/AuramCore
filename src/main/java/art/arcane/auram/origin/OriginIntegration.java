package art.arcane.auram.origin;

import art.arcane.auramprogression.api.ChapterAccess;
import art.arcane.auramprogression.api.OriginAccess;
import net.minecraftforge.fml.ModList;

public final class OriginIntegration {
    private OriginIntegration() {}

    public static void bind() {
        OriginAccess.bind(ZeroDimension::contains, OriginNetwork::aristocratToolHints,
                player -> OriginApi.currentOrigin(player).orElse(null));
        if (ModList.get().isLoaded("ftbquests")) Chapters.bind();
    }

    private static final class Chapters {
        private static void bind() {
            ChapterAccess.bind(OriginQuests::originForChapter, connection -> {
                var state = OriginNetwork.clientState(connection);
                return state == null ? null : state.selected();
            }, OriginQuests::permitsChapterReward);
        }
    }
}
