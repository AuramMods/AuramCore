package art.arcane.auram.compat.thaumcraft;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.infusion.InfusionCraftedEvent;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.DistExecutor;

public final class ThaumcraftProgress {
    private static final ResourceLocation CRYSTALS = ResourceLocation.fromNamespaceAndPath("thaumaturge", "gotcrystals");
    private static final ResourceLocation DREAM = ResourceLocation.fromNamespaceAndPath("thaumaturge", "gotdream");
    private static final ResourceLocation THAUMONOMICON = ResourceLocation.fromNamespaceAndPath("thaumaturge", "gotthaumonomicon");
    private static final String INFUSED = "auram.thaumcraft.infused";
    static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "thaumaturge");
    private static volatile PlayerSection<Enrollment> enrollment;

    private ThaumcraftProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Thaumaturge",
                "Read the aura, distill essentia, and follow arcane research into the Outer Lands.",
                ResourceLocation.fromNamespaceAndPath("thaumaturge", "thaumonomicon"), 0x9367C8);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ThaumcraftProgress::onInfusion);
        ThaumcraftGameplayXp.install();
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ThaumcraftAdaptations::onPedestalPlaced);
        MinecraftForge.EVENT_BUS.addListener(ThaumcraftAdaptations::onDimensionChanged);
        MinecraftForge.EVENT_BUS.addListener(RiftCartographer::examined);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ThaumicDiscovery::openedChest);
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> EssentiaAccountant.register(event.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener(ThaumcraftProgress::onPlayerTick);
        ThaumicSight.register();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ThaumicSightClient::install);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("thaumcraft_enrollment", Enrollment.class, Enrollment::new);
        ThaumcraftAdaptations.register(registrar);
        registrar.listener(new ThaumicDiscovery());
    }

    static boolean hasResearch(ServerPlayer player, ResourceLocation id, boolean discovered) {
        var research = PlayerResearchAccess.of(player);
        return discovered ? research.knows(id) : research.hasCompleted(id);
    }

    public static void startWithThaumonomicon(ServerPlayer player) {
        ResearchManager.complete(player, CRYSTALS);
        ResearchManager.complete(player, DREAM);
        ResearchManager.complete(player, THAUMONOMICON);
        enroll(player);
    }

    public static boolean hasInfused(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(INFUSED);
    }

    private static void onInfusion(InfusionCraftedEvent event) {
        if (event.getPlayer() == null || event.getPlayer() instanceof FakePlayer || event.getResultStack().isEmpty()) return;
        CompoundTag data = event.getPlayer().getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        persisted.putBoolean(INFUSED, true);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
        ThaumcraftGameplayXp.infusion(event.getPlayer());
    }

    private static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player instanceof FakePlayer) return;
        if (player.tickCount % 10 == 0) {
            ThaumicSight.sync(player);
            ThaumicDiscovery.tick(player);
        }
        if (player.tickCount % 15 == 0) showFieldNotes(player);
        if (player.tickCount % 40 == 0) enroll(player);
    }

    static void enroll(ServerPlayer player) {
        var profile = AuramAdapt.profile(player);
        var section = enrollment;
        if (profile == null || section == null) return;

        var access = profile.section(section);
        if (access.granted || !hasResearch(player, CRYSTALS, true)) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            access.granted = true;
            profile.requestSave();
        }
    }

    private static void showFieldNotes(ServerPlayer player) {
        int foreman = ThaumcraftAdaptations.rank(player, ThaumcraftAdaptations.Ability.FOREMAN);
        var note = foreman > 0 ? GolemForeman.inspect(player, foreman) : null;
        if (note == null) {
            int accountant = ThaumcraftAdaptations.rank(player, ThaumcraftAdaptations.Ability.ACCOUNTANT);
            if (accountant > 0) note = EssentiaAccountant.inspect(player, accountant);
        }
        if (note == null) {
            int cartographer = ThaumcraftAdaptations.rank(player, ThaumcraftAdaptations.Ability.CARTOGRAPHER);
            if (cartographer > 0) note = RiftCartographer.inspect(player, cartographer);
        }
        if (note != null) player.displayClientMessage(note, true);
    }

    public static final class Enrollment {
        private boolean granted;
    }

}
