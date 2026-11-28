package art.arcane.auram.compat.thaumcraft;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.infusion.InfusionCraftedEvent;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;

public final class ThaumcraftProgress {
    private static final ResourceLocation CRYSTALS = ResourceLocation.fromNamespaceAndPath("thaumaturge", "gotcrystals");
    private static final ResourceLocation BOOK = ResourceLocation.fromNamespaceAndPath("thaumaturge", "gotthaumonomicon");
    private static final String INFUSED = "auram.thaumcraft.infused";
    // The freely startable welcome in the pack's thaumcraft.snbt.
    private static final long WELCOME_QUEST = 0x7A4A000000000100L;
    private static final long WELCOME_TASK = 0x7A4A000000000101L;
    private static ResourceLocation skill;
    private static volatile PlayerSection<Enrollment> enrollment;

    private ThaumcraftProgress() {}

    public static void install(boolean questsLoaded) {
        skill = AuramSkills.register("thaumaturge", "Thaumaturge",
                "Read the aura, distill essentia, and follow arcane research into the Outer Lands.",
                ResourceLocation.fromNamespaceAndPath("thaumaturge", "thaumonomicon"), 0x9367C8);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ThaumcraftProgress::onInfusion);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.PlayerTickEvent event) -> onPlayerTick(event, questsLoaded));
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("thaumcraft_enrollment", Enrollment.class, Enrollment::new);
    }

    static boolean hasResearch(ServerPlayer player, ResourceLocation id, boolean discovered) {
        var research = PlayerResearchAccess.of(player);
        return discovered ? research.knows(id) : research.hasCompleted(id);
    }

    static boolean hasInfused(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(INFUSED);
    }

    private static void onInfusion(InfusionCraftedEvent event) {
        if (event.getPlayer() == null || event.getPlayer() instanceof FakePlayer || event.getResultStack().isEmpty()) return;
        CompoundTag data = event.getPlayer().getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putBoolean(INFUSED, true);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event, boolean questsLoaded) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player instanceof FakePlayer || player.tickCount % 40 != 0) return;
        var profile = AuramAdapt.profile(player);
        var section = enrollment;
        if (profile == null || section == null) return;

        var access = profile.section(section);
        if (access.granted && (!questsLoaded || access.welcomeSeen)) return;
        boolean started = hasResearch(player, CRYSTALS, true) || hasResearch(player, BOOK, true);
        boolean welcome = questsLoaded && WelcomeQuest.reconcile(player, started);
        if (welcome && !access.welcomeSeen) {
            access.welcomeSeen = true;
            profile.requestSave();
        }
        if (!access.granted && (started || welcome)) {
            var result = AuramSkills.assign(player, skill);
            if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
                access.granted = true;
                profile.requestSave();
            }
        }
    }

    public static final class Enrollment {
        private boolean granted;
        private boolean welcomeSeen;
    }

    // This class is reached only when FTB Quests is present.
    private static final class WelcomeQuest {
        private static boolean reconcile(ServerPlayer player, boolean started) {
            var file = ServerQuestFile.INSTANCE;
            if (file == null || file.getQuest(WELCOME_QUEST) == null) return false;
            var team = file.getOrCreateTeamData(player);
            var welcome = file.getQuest(WELCOME_QUEST);
            if (team.isCompleted(welcome)) return true;
            var task = file.getTask(WELCOME_TASK);
            if (started && task != null && task.getQuest() == welcome) task.submitTask(team, player);
            return team.isCompleted(welcome);
        }
    }
}
