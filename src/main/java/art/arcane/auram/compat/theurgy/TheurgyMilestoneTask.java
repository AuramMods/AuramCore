package art.arcane.auram.compat.theurgy;

import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;

public final class TheurgyMilestoneTask extends AbstractBooleanTask {
    private static TaskType type;
    private String milestone = "discovery";

    private TheurgyMilestoneTask(long id, Quest quest) {
        super(id, quest);
    }

    public static void register() {
        var id = ResourceLocation.fromNamespaceAndPath("auram", "theurgy_milestone");
        type = TaskTypes.register(id, TheurgyMilestoneTask::new, () -> ItemIcon.getItemIcon(BuiltInRegistries.ITEM.get(TheurgyProgress.ICON)));
    }

    @Override
    public TaskType getType() {
        return type;
    }

    @Override
    public Component getAltTitle() {
        if (milestone.startsWith("gear/")) {
            var key = ResourceLocation.tryParse(TheurgyProgress.MOD + ":" + milestone.substring(5));
            var item = key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
            if (item != Items.AIR) return Component.translatable("auram.quest.theurgy.gear", item.getDescription());
        }
        String detail = switch (milestone) {
            case "discovery" -> "discovery";
            case "mine/sal_ammoniac" -> "ore";
            case "rod/attune" -> "attune";
            case "rod/scan", "rod/amethyst", "rod/netherite", "rod/sulfur" -> "survey";
            case "heat/brazier" -> "brazier";
            case "heat/caloric" -> "caloric";
            case "energy/catalyst" -> "catalyst";
            default -> "milestone";
        };
        return Component.translatable("auram.quest.theurgy." + detail);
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
        return TheurgyProgress.has(player, "discovery") && data.canStartTasks(getQuest())
                && TheurgyProgress.qualifies(player, milestone);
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
