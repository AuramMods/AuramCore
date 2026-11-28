package art.arcane.auram.compat.thaumcraft;

import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftblibrary.icon.ImageIcon;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.AbstractBooleanTask;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import dev.ftb.mods.ftbquests.quest.task.TaskTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.util.FakePlayer;

public final class ThaumcraftResearchTask extends AbstractBooleanTask {
    private static TaskType type;
    private String research = "";
    private boolean discovered;
    private boolean firstInfusion;
    private boolean chapterMilestone;
    private ResourceLocation researchId;

    private ThaumcraftResearchTask(long id, Quest quest) {
        super(id, quest);
    }

    public static void register() {
        type = TaskTypes.register(ResourceLocation.fromNamespaceAndPath("auram", "thaumcraft_research"),
                ThaumcraftResearchTask::new, () -> new ImageIcon(ResourceLocation.fromNamespaceAndPath(
                        "thaumaturge", "textures/research/r_researcher1.png")));
    }

    @Override
    public TaskType getType() {
        return type;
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
        if (player instanceof FakePlayer || !data.canStartTasks(getQuest())) return false;
        if (chapterMilestone) return getQuest().hasDependencies() && data.areDependenciesComplete(getQuest());
        if (firstInfusion) return ThaumcraftProgress.hasInfused(player);
        return researchId != null && ThaumcraftProgress.hasResearch(player, researchId, discovered);
    }

    @Override
    public Component getAltTitle() {
        if (chapterMilestone) return Component.translatable("auram.quest.thaumcraft.chapter_milestone");
        if (firstInfusion) return Component.translatable("auram.quest.thaumcraft.infusion");
        return Component.translatable(discovered ? "auram.quest.thaumcraft.discover" : "auram.quest.thaumcraft.research");
    }

    @Override
    public void writeData(CompoundTag tag) {
        super.writeData(tag);
        if (!research.isEmpty()) tag.putString("research", research);
        if (discovered) tag.putBoolean("discovered", true);
        if (firstInfusion) tag.putBoolean("first_infusion", true);
        if (chapterMilestone) tag.putBoolean("chapter_milestone", true);
    }

    @Override
    public void readData(CompoundTag tag) {
        super.readData(tag);
        setResearch(tag.getString("research"));
        discovered = tag.getBoolean("discovered");
        firstInfusion = tag.getBoolean("first_infusion");
        chapterMilestone = tag.getBoolean("chapter_milestone");
    }

    @Override
    public void writeNetData(FriendlyByteBuf buf) {
        super.writeNetData(buf);
        buf.writeUtf(research);
        buf.writeBoolean(discovered);
        buf.writeBoolean(firstInfusion);
        buf.writeBoolean(chapterMilestone);
    }

    @Override
    public void readNetData(FriendlyByteBuf buf) {
        super.readNetData(buf);
        setResearch(buf.readUtf());
        discovered = buf.readBoolean();
        firstInfusion = buf.readBoolean();
        chapterMilestone = buf.readBoolean();
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.addString("research", research, this::setResearch, "");
        config.addBool("discovered", discovered, value -> discovered = value, false);
        config.addBool("first_infusion", firstInfusion, value -> firstInfusion = value, false);
        config.addBool("chapter_milestone", chapterMilestone, value -> chapterMilestone = value, false);
    }

    private void setResearch(String value) {
        research = value;
        var id = ResourceLocation.tryParse(value);
        researchId = id != null && id.getNamespace().equals("thaumaturge") ? id : null;
    }
}
