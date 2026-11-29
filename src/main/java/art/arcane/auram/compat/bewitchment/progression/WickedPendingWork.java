package art.arcane.auram.compat.bewitchment.progression;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class WickedPendingWork extends SavedData {
    private final Map<UUID, CompoundTag> players = new HashMap<>();

    static WickedPendingWork get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                WickedPendingWork::load, WickedPendingWork::new, "auram_wicked_pending");
    }

    private static WickedPendingWork load(CompoundTag tag) {
        var work = new WickedPendingWork();
        for (String player : tag.getAllKeys()) {
            work.players.put(UUID.fromString(player), tag.getCompound(player));
        }
        return work;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        players.forEach((player, receipts) -> tag.put(player.toString(), receipts));
        return tag;
    }

    void awardOnReturn(UUID player, String proof, int firstXp) {
        players.computeIfAbsent(player, ignored -> new CompoundTag()).putInt(proof, firstXp);
        setDirty();
    }

    void restore(ServerPlayer player) {
        var receipts = players.remove(player.getUUID());
        if (receipts == null) return;
        for (String proof : receipts.getAllKeys()) {
            WickedProgress.work(player, proof, receipts.getInt(proof), 0, 0);
        }
        setDirty();
    }
}
