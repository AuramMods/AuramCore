package art.arcane.auram.join;

import dev.ftb.mods.ftbquests.client.ClientQuestFile;
import dev.ftb.mods.ftbquests.net.RequestTeamDataMessage;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import dev.ftb.mods.ftbquests.quest.reward.RewardTypes;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import io.netty.util.AttributeKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.Connection;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

public final class QuestDefinitionClient {
    private static final AttributeKey<Prepared> AGREED = AttributeKey.valueOf("auram.quest.prepared");
    private static Prepared available;
    private static boolean attemptedAtTitle;

    private QuestDefinitionClient() {}

    public static void prepareAtTitle() {
        var mc = Minecraft.getInstance();
        if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null || mc.getSingleplayerServer() != null
                || mc.getConnection() != null || mc.level != null) {
            attemptedAtTitle = false;
            return;
        }
        if (attemptedAtTitle || available != null) return;
        attemptedAtTitle = true;
        var directory = FMLPaths.CONFIGDIR.get().resolve("ftbquests/quests");
        if (!Files.isRegularFile(directory.resolve("data.snbt"))) return;

        // Both the FTB server constructor and its network decoder write process-global
        // type IDs. Scope those writes to this title-thread operation until activation.
        TypeIds previous = TypeIds.capture();
        try {
            var source = new QuestDefinitionWire.PackedFile(directory);
            source.readDataFull(directory);
            var wire = QuestDefinitionWire.encode(source);
            try {
                byte[] digest = QuestDefinitionWire.digest(wire);
                var client = new ClientQuestFile();
                client.readNetDataFull(wire);
                if (!wire.isReadable()) available = new Prepared(digest, client, TypeIds.capture());
            } finally {
                wire.release();
            }
        } catch (RuntimeException e) {
            JoinSnapshots.LOGGER.warn("Could not prepare local FTB quest definitions", e);
        } finally {
            previous.install();
        }
    }

    static boolean reserve(Connection connection, byte[] digest) {
        if (available == null || !Arrays.equals(available.digest, digest)) return false;
        connection.channel().attr(AGREED).set(available);
        available = null;
        return true;
    }

    static void finish(Connection connection, boolean activate) {
        var prepared = connection.channel().attr(AGREED).getAndSet(null);
        if (!activate) return;
        if (prepared == null) throw new IllegalStateException("No FTB quest definitions agreed on this connection");
        prepared.types.install();
        // Same installation boundary and effects as SyncQuestsMessage.handle.
        ClientQuestFile.syncFromServer(prepared.file);
        prepared.file.updateLootCrates();
        new RequestTeamDataMessage().sendToServer();
    }

    private record Prepared(byte[] digest, ClientQuestFile file, TypeIds types) {}

    private record TypeIds(Map<TaskType, Integer> tasks, Map<RewardType, Integer> rewards) {
        static TypeIds capture() {
            Map<TaskType, Integer> tasks = new IdentityHashMap<>();
            TaskTypes.TYPES.values().forEach(type -> tasks.put(type, type.internalId));
            Map<RewardType, Integer> rewards = new IdentityHashMap<>();
            RewardTypes.TYPES.values().forEach(type -> rewards.put(type, type.intId));
            return new TypeIds(tasks, rewards);
        }

        void install() {
            tasks.forEach((type, id) -> type.internalId = id);
            rewards.forEach((type, id) -> type.intId = id);
        }
    }
}
