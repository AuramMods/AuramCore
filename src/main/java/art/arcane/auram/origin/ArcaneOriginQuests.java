package art.arcane.auram.origin;

import art.arcane.auram.compat.botania.BotaniaProgress;
import art.arcane.auram.compat.dimensions.DimensionProgress;
import art.arcane.auram.compat.quests.PersonalQuestReward;
import art.arcane.auram.compat.thaumcraft.ThaumcraftProgress;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.reward.Reward;
import dev.ftb.mods.ftbquests.quest.reward.RewardClaimType;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import dev.ftb.mods.ftbquests.quest.reward.RewardTypes;
import dev.ftb.mods.ftbquests.quest.task.AbstractBooleanTask;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;

import java.util.List;

public final class ArcaneOriginQuests {
    public static final String CHAPTER = "origin_arcane";
    private static final long TRAVEL_REWARD_ID = 0x7AD2010000000611L;
    private static final ResourceLocation TROPHIES = id("origin/arcane/trophies");
    private static final List<String> BOSSES = List.of("hydra", "ur_ghast", "snow_queen");
    private static TaskType milestoneType;
    private static RewardType travelType;

    private ArcaneOriginQuests() {}

    public static void register() {
        milestoneType = TaskTypes.register(id("arcane_origin_milestone"), MilestoneTask::new,
                () -> ItemIcon.getItemIcon(Items.AMETHYST_SHARD));
        travelType = RewardTypes.register(id("origin_travel"), TravelReward::new,
                () -> ItemIcon.getItemIcon(Items.COMPASS));
        MinecraftForge.EVENT_BUS.addListener(ArcaneOriginQuests::onPlayerTick);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("auram", path);
    }

    private static boolean isArcane(ServerPlayer player) {
        return !(player instanceof FakePlayer) && OriginApi.currentOrigin(player).filter(OriginApi.ARCANE::equals).isPresent();
    }

    private static boolean botania(ServerPlayer player) {
        return ModList.get().isLoaded("botania") && BotaniaProgress.hasCraftedRune(player);
    }

    private static boolean thaumcraft(ServerPlayer player) {
        return ModList.get().isLoaded("thaumaturge") && ThaumcraftProgress.hasInfused(player);
    }

    private static boolean forest(ServerPlayer player) {
        var advancement = player.server.getAdvancements().getAdvancement(TROPHIES);
        var trophies = advancement == null ? null : player.getAdvancements().getOrStartProgress(advancement);
        int proven = 0;
        for (var boss : BOSSES) {
            var collected = trophies == null ? null : trophies.getCriterion(boss);
            if ((collected != null && collected.isDone())
                    || DimensionProgress.completed(player, id("dimensions/nightowl/" + boss))) proven++;
        }
        return proven >= 2;
    }

    private static boolean qualified(ServerPlayer player) {
        return isArcane(player) && (botania(player) || thaumcraft(player)) && forest(player);
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 40 != 0 || !player.isAlive() || OriginReset.pending(player)
                || !isArcane(player) || OriginApi.isOriginTravelUnlocked(player)) return;
        var file = ServerQuestFile.INSTANCE;
        if (file == null || !(file.getReward(TRAVEL_REWARD_ID) instanceof TravelReward reward)) return;
        var team = TeamData.get(player);
        if (team == null || !team.isCompleted(reward.getQuest())) return;
        // A teammate can finish the shared quest before this player earns their own evidence.
        if (team.getClaimType(player.getUUID(), reward) == RewardClaimType.CAN_CLAIM
                && reward.canClaim(player, false)) team.claimReward(player, reward, false);
    }

    private static final class MilestoneTask extends AbstractBooleanTask {
        private String milestone = "arrive";

        private MilestoneTask(long id, Quest quest) {
            super(id, quest);
        }

        @Override
        public TaskType getType() {
            return milestoneType;
        }

        @Override
        public Component getAltTitle() {
            return Component.translatable("auram.quest.arcane_origin." + milestone);
        }

        @Override
        public int autoSubmitOnPlayerTick() {
            return 40;
        }

        @Override
        public boolean checkOnLogin() {
            return true;
        }

        @Override
        public boolean canSubmit(TeamData data, ServerPlayer player) {
            if (!isArcane(player) || OriginReset.pending(player) || !data.canStartTasks(getQuest())) return false;
            return switch (milestone) {
                case "arrive" -> true;
                case "botania" -> botania(player);
                case "thaumcraft" -> thaumcraft(player);
                case "magic" -> botania(player) || thaumcraft(player);
                case "forest" -> forest(player);
                case "release" -> qualified(player);
                default -> false;
            };
        }

        @Override
        public void writeData(CompoundTag tag) {
            super.writeData(tag);
            tag.putString("milestone", milestone);
        }

        @Override
        public void readData(CompoundTag tag) {
            super.readData(tag);
            milestone = tag.getString("milestone");
        }

        @Override
        public void writeNetData(FriendlyByteBuf buffer) {
            super.writeNetData(buffer);
            buffer.writeUtf(milestone);
        }

        @Override
        public void readNetData(FriendlyByteBuf buffer) {
            super.readNetData(buffer);
            milestone = buffer.readUtf();
        }
    }

    private static final class TravelReward extends Reward implements PersonalQuestReward {
        private TravelReward(long id, Quest quest) {
            super(id, quest);
        }

        @Override
        public RewardType getType() {
            return travelType;
        }

        @Override
        public Component getAltTitle() {
            return Component.translatable("auram.quest.arcane_origin.travel");
        }

        @Override
        public boolean canClaim(ServerPlayer player, boolean notify) {
            boolean allowed = CHAPTER.equals(getQuestChapter().getFilename())
                    && !OriginReset.pending(player) && qualified(player);
            if (!allowed && notify) {
                player.displayClientMessage(Component.translatable("auram.quest.arcane_origin.personal_progress"), true);
            }
            return allowed;
        }

        @Override
        public void claim(ServerPlayer player, boolean notify) {
            if (!OriginApi.isOriginTravelUnlocked(player) && canClaim(player, notify)) {
                OriginApi.setOriginTravelUnlocked(player, true);
                player.displayClientMessage(Component.translatable("auram.quest.arcane_origin.unlocked"), true);
            }
        }
    }
}
