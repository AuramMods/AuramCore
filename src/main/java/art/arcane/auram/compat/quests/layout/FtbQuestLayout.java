package art.arcane.auram.compat.quests.layout;

import com.mojang.logging.LogUtils;
import dev.ftb.mods.ftbquests.quest.BaseQuestFile;
import dev.ftb.mods.ftbquests.quest.Chapter;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.QuestLink;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FtbQuestLayout {
    private static final Logger LOGGER = LogUtils.getLogger();
    // These chapters have authored maps with deliberately placed progression regions.
    private static final Set<Long> AUTHORED_LAYOUTS = Set.of(0x7AAB000000000000L, 0x7AAC000000000000L, 0x7AAD000000000000L, 0x7AAE000000000000L, 0x7AAF000000000000L, 0x7AB0000000000000L);

    private FtbQuestLayout() {}

    public static void solve(BaseQuestFile file) {
        for (Chapter chapter : file.getAllChapters()) {
            if (!AUTHORED_LAYOUTS.contains(chapter.getId())) solve(chapter, file.isServerSide());
        }
    }

    private static void solve(Chapter chapter, boolean server) {
        List<PlacedQuest> icons = new ArrayList<>();
        for (Quest quest : chapter.getQuests()) {
            icons.add(new PlacedQuest(quest, null));
        }
        for (QuestLink link : chapter.getQuestLinks()) {
            link.getQuest().ifPresent(quest -> icons.add(new PlacedQuest(quest, link)));
        }

        Map<Long, List<PlacedQuest>> byQuest = new HashMap<>();
        for (PlacedQuest icon : icons) {
            byQuest.computeIfAbsent(icon.quest().getId(), id -> new ArrayList<>()).add(icon);
        }
        List<QuestLayout.Dependency> lines = new ArrayList<>();
        for (PlacedQuest target : icons) {
            if (target.quest().shouldHideDependencyLines()) continue;
            target.quest().streamDependencies().forEach(dependency -> {
                if (!(dependency instanceof Quest quest) || !quest.isValid() || quest.shouldHideDependentLines()) return;
                for (PlacedQuest source : byQuest.getOrDefault(quest.getId(), List.of())) {
                    lines.add(new QuestLayout.Dependency(source.id(), target.id()));
                }
            });
        }

        QuestLayout.Result result = QuestLayout.solve(chapter.getId(), icons.stream().map(PlacedQuest::node).toList(), lines);
        for (PlacedQuest icon : icons) {
            QuestLayout.Position position = result.positions().get(icon.id());
            if (position != null) icon.move(position);
        }
        if (server && !result.positions().isEmpty()) {
            LOGGER.info("Quest layout {} {}: {} icons moved, {} crossings before and {} after",
                    Long.toHexString(chapter.getId()), result.change(), result.positions().size(), result.before(), result.after());
        }
    }

    private record PlacedQuest(Quest quest, QuestLink link) {
        long id() {
            return link == null ? quest.getId() : link.getId();
        }

        QuestLayout.Node node() {
            return link == null
                    ? new QuestLayout.Node(id(), new QuestLayout.Position(quest.getX(), quest.getY()),
                            quest.getWidth(), quest.getHeight())
                    : new QuestLayout.Node(id(), new QuestLayout.Position(link.getX(), link.getY()),
                            link.getWidth(), link.getHeight());
        }

        void move(QuestLayout.Position position) {
            if (link == null) {
                quest.setX(position.x());
                quest.setY(position.y());
            } else {
                link.setPosition(position.x(), position.y());
            }
        }
    }
}
