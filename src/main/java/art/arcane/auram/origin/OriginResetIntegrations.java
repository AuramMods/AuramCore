package art.arcane.auram.origin;

import art.arcane.adapt.AdaptCore;
import art.arcane.adapt.engine.world.AdaptServer;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.util.UUIDTypeAdapter;
import dev.ftb.mods.ftbquests.net.SyncTeamDataMessage;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.util.QuestKey;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.data.PartyTeam;
import moze_intel.projecte.api.capabilities.PECapabilities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

final class OriginResetIntegrations {
    private OriginResetIntegrations() {}

    static boolean wipe(ServerPlayer player) {
        var mods = ModList.get();
        boolean complete = true;
        if (mods.isLoaded("ftbquests") && mods.isLoaded("ftbteams")) {
            complete &= OriginReset.attempt(player, "clearing FTB Quests data", () -> Quests.wipe(player));
        }
        if (mods.isLoaded("thaumaturge")) {
            complete &= OriginReset.attempt(player, "clearing Thaumaturge research", () -> Thaumaturge.wipe(player));
        }
        if (mods.isLoaded("projecte")) {
            complete &= OriginReset.attempt(player, "clearing ProjectE knowledge", () -> ProjectE.wipe(player));
        }
        if (mods.isLoaded("gamestages")) {
            complete &= OriginReset.attempt(player, "clearing Game Stages", () -> {
                var source = player.createCommandSourceStack().withPermission(4).withSuppressedOutput();
                player.server.getCommands().performPrefixedCommand(source, "gamestage clear @s");
            });
        }
        return complete;
    }

    static CompletableFuture<Void> wipeAdapt(ServerPlayer player) {
        return ModList.get().isLoaded("adapt") ? Adapt.wipe(player) : CompletableFuture.completedFuture(null);
    }

    static void clearSharedQuestHistory(CompoundTag data, UUID playerId) {
        var rewards = data.getCompound("claimed_rewards");
        for (String key : new ArrayList<>(rewards.getAllKeys())) {
            if (playerId.equals(QuestKey.fromString(key).uuid())) rewards.remove(key);
        }
        data.getCompound("player_data").remove(UUIDTypeAdapter.fromUUID(playerId));
    }

    private static final class Adapt {
        static CompletableFuture<Void> wipe(ServerPlayer player) {
            return AdaptCore.get().getAdaptServer().resetPlayerData(player.getUUID()).thenAccept(result -> {
                if (result == AdaptServer.PlayerDataResetResult.DISPATCH_REJECTED) {
                    throw new IllegalStateException("Adapt did not accept the reset");
                }
            });
        }
    }

    private static final class Thaumaturge {
        static void wipe(ServerPlayer player) {
            var research = PlayerResearchAccess.of(player);
            research.wipe();
            research.queueSync(player);
        }
    }

    private static final class ProjectE {
        static void wipe(ServerPlayer player) {
            player.getCapability(PECapabilities.KNOWLEDGE_CAPABILITY).ifPresent(knowledge -> {
                knowledge.setFullKnowledge(false);
                knowledge.clearKnowledge();
                knowledge.setEmc(BigInteger.ZERO);
                knowledge.sync(player);
            });
        }
    }

    private static final class Quests {
        static void wipe(ServerPlayer player) throws CommandSyntaxException {
            ServerQuestFile file = ServerQuestFile.INSTANCE;
            var manager = FTBTeamsAPI.api().getManager();
            UUID id = player.getUUID();
            Team current = manager.getTeamForPlayer(player).orElseThrow();
            Team personal = manager.getPlayerTeamForPlayerID(id).orElseThrow();
            if (current instanceof PartyTeam party && party.getMembers().size() > 1) {
                if (id.equals(party.getOwner())) transferParty(player, party);
                party.leave(id);
                clearPersonalHistory(file, party, id);
                current = personal;
            }

            resetTeam(file, personal);
            // A one-player party can keep its claims and identity while its quest data is cleared.
            if (current instanceof PartyTeam && !current.getId().equals(personal.getId())) resetTeam(file, current);
            file.clearCachedData();
            file.saveNow();
        }

        private static void transferParty(ServerPlayer player, PartyTeam party) throws CommandSyntaxException {
            UUID next = party.getMembers().stream().filter(id -> !id.equals(player.getUUID()))
                    .sorted(Comparator.<UUID>comparingInt(id -> party.getRankForPlayer(id).getPower()).reversed()
                            .thenComparing(Comparator.naturalOrder()))
                    .findFirst().orElseThrow();
            var online = player.server.getPlayerList().getPlayer(next);
            var profile = online != null ? online.getGameProfile() : player.server.getProfileCache().get(next)
                    .orElseGet(() -> new GameProfile(next, next.toString()));
            party.transferOwnership(player.createCommandSourceStack().withSuppressedOutput(), profile);
        }

        private static void clearPersonalHistory(ServerQuestFile file, Team team, UUID id) {
            var existing = file.getOrCreateTeamData(team);
            var tag = existing.serializeNBT();
            clearSharedQuestHistory(tag, id);
            var replacement = new TeamData(team.getId(), file);
            replacement.deserializeNBT(tag);
            file.addData(replacement, true);
            replacement.markDirty();
            new SyncTeamDataMessage(replacement, true).sendTo(team.getOnlineMembers());
        }

        private static void resetTeam(ServerQuestFile file, Team team) {
            var replacement = new TeamData(team.getId(), file, team.getShortName());
            file.addData(replacement, true);
            replacement.markDirty();
            new SyncTeamDataMessage(replacement, true).sendTo(team.getOnlineMembers());
        }
    }
}
