package art.arcane.auram.compat.astral;

import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.AbstractBooleanTask;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import hellfirepvp.astralsorcery.common.lib.ItemsAS;
import hellfirepvp.astralsorcery.common.research.ResearchFlag;
import hellfirepvp.astralsorcery.common.research.ResearchTier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

public final class AstralMilestoneTask extends AbstractBooleanTask {
    private static final StringRepresentable.EnumCodec<ResearchTier> TIERS = StringRepresentable.fromEnum(ResearchTier::values);
    private static TaskType type;
    private String milestone = "discovery";

    private AstralMilestoneTask(long id, Quest quest) {
        super(id, quest);
    }

    public static void register() {
        var id = ResourceLocation.fromNamespaceAndPath("auram", "astral_milestone");
        type = TaskTypes.register(id, AstralMilestoneTask::new, () -> ItemIcon.getItemIcon(ItemsAS.ASTROLABE.get()));
    }

    @Override
    public TaskType getType() {
        return type;
    }

    @Override
    public Component getAltTitle() {
        return Component.translatable("discovery".equals(milestone)
                ? "auram.quest.astral.discovery" : "auram.quest.astral.milestone");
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
        if (!AstralProgress.eligible(player) || !data.canStartTasks(getQuest())) return false;
        return switch (milestone) {
            case "discovery" -> AstralProgress.discovered(player);
            case "tome" -> AstralProgress.advancement(player, AstralProgress.id("root"))
                    || AstralProgress.research(player).hasLearnedToNavigateTome()
                    || AstralProgress.hasTier(player, ResearchTier.ILLUMINATION);
            case "charted" -> !AstralProgress.research(player).getSeenConstellations().isEmpty();
            case "memorized" -> !AstralProgress.research(player).getKnownConstellations().isEmpty();
            case "focal_point" -> !AstralProgress.research(player).getSeenFocalPoints().isEmpty();
            case "bound_lumen" -> AstralProgress.foundBinding(player);
            case "artifact" -> AstralProgress.research(player).isFlagSet(ResearchFlag.HAS_OBTAINED_ARTIFACT);
            case "attuned" -> AstralProgress.research(player).wasOnceAttuned()
                    || AstralProgress.advancement(player, AstralProgress.id("attune_player"));
            case "infused", "gateway", "iridescent_tool", "artifact_enhanced" -> AstralProgress.flag(player, milestone);
            default -> checkQualifiedMilestone(player);
        };
    }

    private boolean checkQualifiedMilestone(ServerPlayer player) {
        int divider = milestone.indexOf('/');
        if (divider < 1 || divider == milestone.length() - 1) return false;
        String category = milestone.substring(0, divider);
        String value = milestone.substring(divider + 1);
        return switch (category) {
            case "tier" -> {
                var tier = TIERS.byName(value);
                yield tier != null && AstralProgress.hasTier(player, tier);
            }
            case "advancement" -> {
                var id = ResourceLocation.tryBuild(AstralProgress.ASTRA, value);
                yield id != null && AstralProgress.advancement(player, id);
            }
            case "recipe" -> ResourceLocation.tryBuild(AstralProgress.ASTRA, value) != null && AstralProgress.flag(player, milestone);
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
    public void writeNetData(FriendlyByteBuf buf) {
        super.writeNetData(buf);
        buf.writeUtf(milestone);
    }

    @Override
    public void readNetData(FriendlyByteBuf buf) {
        super.readNetData(buf);
        milestone = buf.readUtf();
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.addString("milestone", milestone, value -> milestone = value, "discovery");
    }
}
