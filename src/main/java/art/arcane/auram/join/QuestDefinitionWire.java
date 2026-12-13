package art.arcane.auram.join;

import dev.ftb.mods.ftbquests.net.SyncQuestsMessage;
import dev.ftb.mods.ftbquests.quest.BaseQuestFile;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.fml.ModList;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class QuestDefinitionWire {
    private QuestDefinitionWire() {}

    /** Implemented on each live server quest file. The digest object also identifies its revision. */
    public interface Revision {
        byte[] auram$definitionDigest();
        void auram$invalidateDefinitions();
    }

    /** Reads just the definitions from the built pack, without installing a server or loading team data. */
    public static final class PackedFile extends ServerQuestFile {
        private final Path directory;

        PackedFile(Path directory) {
            super(null);
            this.directory = directory;
        }

        @Override public Path getFolder() { return directory; }
        @Override public boolean isLoading() { return true; }
    }

    public static FriendlyByteBuf encode(BaseQuestFile file) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            file.writeNetDataFull(buffer);
            return buffer;
        } catch (RuntimeException | Error e) {
            buffer.release();
            throw e;
        }
    }

    public record Snapshot(byte[] digest, byte[] payload) {
        public static Snapshot capture(BaseQuestFile file) {
            var wire = encode(file);
            try {
                byte[] digest = QuestDefinitionWire.digest(wire);
                byte[] payload = new byte[wire.readableBytes()];
                wire.readBytes(payload);
                return new Snapshot(digest, payload);
            } finally {
                wire.release();
            }
        }

        public SyncQuestsMessage fullMessage(BaseQuestFile file) {
            return new SyncQuestsMessage(file) {
                @Override public void write(FriendlyByteBuf buffer) {
                    buffer.writeBytes(payload);
                }
            };
        }
    }

    public static byte[] digest(FriendlyByteBuf payload) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        // FTB writes the task and reward type tables into the payload. Item stacks and
        // icons use raw Minecraft item IDs, including FTB's own ForgeCaps stack codec.
        for (String mod : new String[]{"ftbquests", "ftblibrary", "auram"}) {
            String version = ModList.get().getModContainerById(mod).orElseThrow().getModInfo().getVersion().toString();
            digest.update(version.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
        }
        var items = BuiltInRegistries.ITEM;
        items.keySet().stream().sorted().forEach(name -> {
            digest.update(name.toString().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            int id = items.getId(items.get(name));
            digest.update((byte) (id >>> 24));
            digest.update((byte) (id >>> 16));
            digest.update((byte) (id >>> 8));
            digest.update((byte) id);
        });
        digest.update(payload.nioBuffer());
        return digest.digest();
    }
}
