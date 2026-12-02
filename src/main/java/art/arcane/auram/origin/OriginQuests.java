package art.arcane.auram.origin;

import art.arcane.auram.compat.ars.ArsProgress;
import art.arcane.auram.compat.astral.AstralProgress;
import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import art.arcane.auram.compat.botania.BotaniaProgress;
import art.arcane.auram.compat.create.progression.CreationistProgress;
import art.arcane.auram.compat.dimensions.DimensionProgress;
import art.arcane.auram.compat.enderio.EnderProgress;
import art.arcane.auram.compat.engineer.EngineerProgress;
import art.arcane.auram.compat.networking.NetworkingProgress;
import art.arcane.auram.compat.quests.PersonalQuestReward;
import art.arcane.auram.compat.terramity.AdventuringProgress;
import art.arcane.auram.compat.thaumcraft.ThaumcraftProgress;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftbquests.net.TogglePinnedResponseMessage;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;

import java.util.List;

public final class OriginQuests {
    private static final ResourceLocation TROPHIES = id("origin/arcane/trophies");
    private static final List<String> BOSSES = List.of("hydra", "ur_ghast", "snow_queen");
    private static RewardType travelType;
    private static RewardType hybridType;
    private static final long ARISTOCRAT_BASE = 0x7AD2060000000000L;
    private static final long HYBRID_REWARD = ARISTOCRAT_BASE + 0x0911;
    private static final String AUTO_TRACKED_ARISTOCRAT_QUESTS = "AutoTrackedAristocratQuests";

    private OriginQuests() {}

    private enum Chapter {
        ARCANE("origin_arcane", OriginApi.ARCANE, "arcane_origin", 0x7AD2010000000611L, Items.AMETHYST_SHARD),
        HELLSCAPE("origin_hellscape", OriginApi.HELL, "hell_origin", 0x7AD2020000000611L, Items.MAGMA_CREAM),
        DUNE("origin_dune", OriginApi.DUNE, "dune_origin", 0x7AD2030000000911L, Items.CHISELED_SANDSTONE),
        UMBRAL("origin_umbral", OriginApi.UMBRAL, "umbral_origin", 0x7AD2040000000811L, Items.CRYING_OBSIDIAN),
        CLOUD("origin_cloud", OriginApi.CLOUD, "cloud_origin", 0x7AD2050000000B11L, Items.FEATHER),
        ARISTOCRAT("origin_aristocrat", OriginApi.ARISTOCRAT, "aristocrat_origin", ARISTOCRAT_BASE + 0x0A11, Items.GOLD_INGOT);

        final String filename;
        final ResourceLocation origin;
        final String translation;
        final long rewardId;
        final Item icon;
        TaskType milestoneType;

        Chapter(String filename, ResourceLocation origin, String translation, long rewardId, Item icon) {
            this.filename = filename;
            this.origin = origin;
            this.translation = translation;
            this.rewardId = rewardId;
            this.icon = icon;
        }

        Component text(String key) {
            return Component.translatable("auram.quest." + translation + "." + key);
        }
    }

    public static void register() {
        for (var chapter : Chapter.values()) {
            chapter.milestoneType = TaskTypes.register(id(chapter.translation + "_milestone"),
                    (taskId, quest) -> new MilestoneTask(taskId, quest, chapter),
                    () -> ItemIcon.getItemIcon(chapter.icon));
        }
        travelType = RewardTypes.register(id("origin_travel"), TravelReward::new,
                () -> ItemIcon.getItemIcon(Items.COMPASS));
        hybridType = RewardTypes.register(id("aristocrat_hybrid"), HybridReward::new,
                () -> ItemIcon.getItemIcon(Items.IRON_SHOVEL));
        MinecraftForge.EVENT_BUS.addListener(OriginQuests::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST,
                AristocratProgress::onManorContainer);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("auram", path);
    }

    private static Chapter chapterFor(String filename) {
        for (var chapter : Chapter.values()) {
            if (chapter.filename.equals(filename)) return chapter;
        }
        return null;
    }

    public static ResourceLocation originForChapter(String filename) {
        var chapter = chapterFor(filename);
        return chapter == null ? null : chapter.origin;
    }

    public static boolean permitsChapterReward(ServerPlayer player, String filename, Reward reward) {
        var chapter = chapterFor(filename);
        if (chapter == null) return true;
        if (!belongsTo(player, chapter)) return false;
        if (chapter != Chapter.ARISTOCRAT || reward instanceof PersonalQuestReward) return true;
        return reward.getQuest().getTasks().stream().allMatch(task ->
                !(task instanceof MilestoneTask milestone) || AristocratProgress.qualifies(player, milestone.milestone));
    }

    private static boolean belongsTo(ServerPlayer player, Chapter chapter) {
        return !(player instanceof FakePlayer) && !OriginReset.pending(player)
                && OriginApi.currentOrigin(player).filter(chapter.origin::equals).isPresent();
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

    private static boolean altarTier(ServerPlayer player, int tier) {
        return ModList.get().isLoaded("bloodmagic") && BloodMagicProgress.hasUsedAltarTier(player, tier);
    }

    private static boolean bloodMagic(ServerPlayer player) {
        return altarTier(player, 3) && BloodMagicProgress.hasMadeImbuedSlate(player);
    }

    private static boolean gundalf(ServerPlayer player) {
        return ModList.get().isLoaded("terramity") && AdventuringProgress.has(player, "boss/gundalf");
    }

    private static boolean createWork(ServerPlayer player, String work) {
        return ModList.get().isLoaded("create") && CreationistProgress.has(player, "work/" + work);
    }

    private static boolean engineerWork(ServerPlayer player, String work) {
        return ModList.get().isLoaded("immersiveengineering") && EngineerProgress.has(player, "work/" + work);
    }

    private static boolean engineering(ServerPlayer player) {
        return engineerWork(player, "blast_furnace") && engineerWork(player, "metal_press");
    }

    private static boolean workshop(ServerPlayer player) {
        return createWork(player, "precision") || engineering(player);
    }

    private static boolean pharaoh(ServerPlayer player) {
        return DimensionProgress.completed(player, id("dimensions/arid/pharaoh"));
    }

    private static boolean networking(ServerPlayer player, String proof) {
        return ModList.get().isLoaded("ae2") && NetworkingProgress.has(player, proof);
    }

    private static boolean storage(ServerPlayer player) {
        return networking(player, "umbral/storage/in") && networking(player, "umbral/storage/out");
    }

    private static boolean enderIo(ServerPlayer player, String proof) {
        return ModList.get().isLoaded("enderio") && EnderProgress.has(player, proof);
    }

    private static boolean enderWorkshop(ServerPlayer player) {
        return enderIo(player, "operation/sag_mill") && enderIo(player, "routed_energy")
                && enderIo(player, "recipe/alloy_smelting/energetic_alloy_ingot");
    }

    private static boolean midnight(ServerPlayer player, String proof) {
        return DimensionProgress.completed(player, id("dimensions/umbral/" + proof));
    }

    private static boolean arsSpell(ServerPlayer player) {
        return ModList.get().isLoaded("arsmagicalegacy") && ArsProgress.hasMadeAndCastSpell(player);
    }

    private static boolean arsWorkshop(ServerPlayer player) {
        return ModList.get().isLoaded("arsmagicalegacy") && ArsProgress.hasAdvancedEtheriumWorkshop(player);
    }

    private static boolean astralResonance(ServerPlayer player) {
        return ModList.get().isLoaded("astralsorcery") && AstralProgress.hasReachedResonance(player);
    }

    private static boolean astralAttunement(ServerPlayer player) {
        return astralResonance(player) && AstralProgress.hasAttuned(player);
    }

    private static boolean aether(ServerPlayer player, String proof) {
        return DimensionProgress.completed(player, id("dimensions/heavenly/" + proof));
    }

    private static boolean qualified(ServerPlayer player, Chapter chapter) {
        return belongsTo(player, chapter) && switch (chapter) {
            case ARCANE -> (botania(player) || thaumcraft(player)) && forest(player);
            case HELLSCAPE -> bloodMagic(player) && gundalf(player);
            case DUNE -> workshop(player) && pharaoh(player);
            case UMBRAL -> storage(player) && enderWorkshop(player) && midnight(player, "caverns")
                    && midnight(player, "hunter");
            case CLOUD -> arsWorkshop(player) && astralAttunement(player) && aether(player, "gravitite")
                    && aether(player, "slider") && aether(player, "valkyrie_queen") && aether(player, "sun_spirit");
            case ARISTOCRAT -> AristocratProgress.qualifies(player, "release");
        };
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 40 != 0 || !player.isAlive() || OriginApi.isOriginTravelUnlocked(player)) return;
        var file = ServerQuestFile.INSTANCE;
        if (file == null) return;
        for (var chapter : Chapter.values()) {
            if (!belongsTo(player, chapter)) continue;
            if (chapter == Chapter.ARISTOCRAT) {
                if (!AristocratProgress.hybrid(player) && file.getReward(HYBRID_REWARD) instanceof HybridReward hybrid) {
                    claimWhenReady(player, hybrid, hybrid);
                }
                autoTrackAristocratQuests(player, file);
            }
            if (file.getReward(chapter.rewardId) instanceof TravelReward reward) claimWhenReady(player, reward, reward);
            return;
        }
    }

    private static void autoTrackAristocratQuests(ServerPlayer player, ServerQuestFile file) {
        var chapter = file.getChapter(ARISTOCRAT_BASE);
        var team = TeamData.get(player);
        if (chapter == null || team == null) return;

        var profile = OriginApi.profile(player);
        var tracked = profile.getCompound(AUTO_TRACKED_ARISTOCRAT_QUESTS);
        boolean changed = false;
        for (var quest : chapter.getQuests()) {
            if (team.isCompleted(quest) || !team.areDependenciesComplete(quest) || !team.canStartTasks(quest)
                    || quest.getTasks().stream().noneMatch(task -> task instanceof MilestoneTask milestone
                    && milestone.getMaxProgress() > 1)) continue;
            long id = quest.getId();
            String key = Long.toHexString(id);
            if (tracked.getBoolean(key)) continue;

            // Pin each quest once per origin so manual unpinning survives a relog.
            tracked.putBoolean(key, true);
            changed = true;
            if (!team.isQuestPinned(player, id)) {
                team.setQuestPinned(player, id, true);
                new TogglePinnedResponseMessage(id, true).sendTo(player);
            }
        }
        if (changed) {
            profile.put(AUTO_TRACKED_ARISTOCRAT_QUESTS, tracked);
            OriginApi.save(player, profile);
        }
    }

    private static void claimWhenReady(ServerPlayer player, Reward reward, PersonalQuestReward claim) {
        var team = TeamData.get(player);
        // A teammate can finish the shared quest before this player earns their own evidence.
        if (team != null && team.isCompleted(reward.getQuest())
                && team.getClaimType(player.getUUID(), reward) == RewardClaimType.CAN_CLAIM
                && claim.canClaim(player, false)) team.claimReward(player, reward, false);
    }

    private static final class MilestoneTask extends AbstractBooleanTask {
        private final Chapter chapter;
        private String milestone = "arrive";

        private MilestoneTask(long id, Quest quest, Chapter chapter) {
            super(id, quest);
            this.chapter = chapter;
        }

        @Override
        public TaskType getType() {
            return chapter.milestoneType;
        }

        @Override
        public Component getAltTitle() {
            return chapter.text(milestone);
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
        public long getMaxProgress() {
            if (chapter != Chapter.ARISTOCRAT) return 1;
            return switch (milestone) {
                case "first_edits" -> AristocratProgress.POWER_WORK;
                case "hybrid" -> AristocratProgress.HYBRID_WORK;
                case "release" -> AristocratProgress.SURVIVAL_WORK;
                default -> 1;
            };
        }

        @Override
        public String formatMaxProgress() {
            return Long.toString(getMaxProgress());
        }

        @Override
        public String formatProgress(TeamData data, long progress) {
            return getMaxProgress() == 1 ? super.formatProgress(data, progress) : Long.toString(progress);
        }

        @Override
        public void submitTask(TeamData data, ServerPlayer player, net.minecraft.world.item.ItemStack stack) {
            long max = getMaxProgress();
            if (max == 1) {
                super.submitTask(data, player, stack);
                return;
            }
            if (!checkTaskSequence(data)) return;
            if (!chapter.filename.equals(getQuestChapter().getFilename()) || !belongsTo(player, chapter)
                    || !data.canStartTasks(getQuest())) return;
            boolean complete = canSubmit(data, player);
            long progress = complete ? max : switch (milestone) {
                case "first_edits", "hybrid" -> AristocratProgress.rohTotal(player);
                case "release" -> Math.max(AristocratProgress.placements(player), AristocratProgress.removals(player));
                default -> 0;
            };
            progress = Math.min(progress, complete ? max : max - 1);
            if (progress > data.getProgress(this)) data.setProgress(this, progress);
        }

        @Override
        public boolean canSubmit(TeamData data, ServerPlayer player) {
            if (!chapter.filename.equals(getQuestChapter().getFilename()) || !belongsTo(player, chapter)
                    || !data.canStartTasks(getQuest())) return false;
            if (milestone.equals("arrive")) return true;
            if (milestone.equals("release")) return qualified(player, chapter);
            return switch (chapter) {
                case ARCANE -> switch (milestone) {
                    case "botania" -> botania(player);
                    case "thaumcraft" -> thaumcraft(player);
                    case "magic" -> botania(player) || thaumcraft(player);
                    case "forest" -> forest(player);
                    default -> false;
                };
                case HELLSCAPE -> switch (milestone) {
                    case "altar_2" -> altarTier(player, 2);
                    case "blood_magic" -> bloodMagic(player);
                    case "fabric" -> gundalf(player) || ModList.get().isLoaded("terramity")
                            && AdventuringProgress.qualifies(player, "gear/terramity:occult_fabric");
                    case "gundalf" -> gundalf(player);
                    default -> false;
                };
                case DUNE -> switch (milestone) {
                    case "mix" -> createWork(player, "mix") || createWork(player, "precision");
                    case "precision" -> createWork(player, "precision");
                    case "coke" -> engineerWork(player, "coke_oven") || engineering(player);
                    case "engineering" -> engineering(player);
                    case "workshop" -> workshop(player);
                    case "pyramid" -> pharaoh(player) || DimensionProgress.completed(player, id("dimensions/arid/pyramid"));
                    case "pharaoh" -> pharaoh(player);
                    default -> false;
                };
                case UMBRAL -> switch (milestone) {
                    case "inscriber" -> networking(player, "inscriber/work") || storage(player);
                    case "storage" -> storage(player);
                    case "conductive" -> enderIo(player, "recipe/alloy_smelting/conductive_alloy_ingot")
                            || enderWorkshop(player);
                    case "workshop" -> enderWorkshop(player);
                    case "caverns", "hunter" -> midnight(player, milestone);
                    default -> false;
                };
                case CLOUD -> switch (milestone) {
                    case "zanite", "gravitite", "slider", "valkyrie_queen", "sun_spirit" ->
                            aether(player, milestone);
                    case "ars_spell" -> arsSpell(player);
                    case "ars_workshop" -> arsWorkshop(player);
                    case "resonance" -> astralResonance(player);
                    case "attunement" -> astralAttunement(player);
                    default -> false;
                };
                case ARISTOCRAT -> AristocratProgress.qualifies(player, milestone);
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

    private static final class HybridReward extends Reward implements PersonalQuestReward {
        private HybridReward(long id, Quest quest) {
            super(id, quest);
        }

        @Override
        public RewardType getType() {
            return hybridType;
        }

        @Override
        public Component getAltTitle() {
            return Chapter.ARISTOCRAT.text("hybrid_reward");
        }

        @Override
        public boolean canClaim(ServerPlayer player, boolean notify) {
            return Chapter.ARISTOCRAT.filename.equals(getQuestChapter().getFilename())
                    && belongsTo(player, Chapter.ARISTOCRAT) && AristocratProgress.qualifies(player, "hybrid");
        }

        @Override
        public void claim(ServerPlayer player, boolean notify) {
            if (!OriginApi.isOriginTravelUnlocked(player) && !AristocratProgress.hybrid(player) && canClaim(player, notify)) {
                AristocratProgress.grantHybrid(player);
                player.displayClientMessage(Chapter.ARISTOCRAT.text("hybrid_granted"), true);
            }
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
            return Component.translatable("auram.quest.origin_travel");
        }

        @Override
        public boolean canClaim(ServerPlayer player, boolean notify) {
            var chapter = chapterFor(getQuestChapter().getFilename());
            boolean allowed = chapter != null && qualified(player, chapter);
            if (!allowed && notify && chapter != null) {
                player.displayClientMessage(chapter.text("personal_progress"), true);
            }
            return allowed;
        }

        @Override
        public void claim(ServerPlayer player, boolean notify) {
            if (!OriginApi.isOriginTravelUnlocked(player) && canClaim(player, notify)) {
                OriginApi.setOriginTravelUnlocked(player, true);
                if (getQuestChapter().getFilename().equals(Chapter.ARISTOCRAT.filename)) OriginNetwork.sync(player);
                player.displayClientMessage(chapterFor(getQuestChapter().getFilename()).text("unlocked"), true);
            }
        }
    }
}
