package art.arcane.auram.origin;

import art.arcane.auram.books.BookLibraryNetwork;
import art.arcane.auram.compat.accounting.AccountingProgress;
import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import art.arcane.auram.compat.ars.ArsProgress;
import art.arcane.auram.compat.arsnouveau.NouveauProgress;
import art.arcane.auram.compat.astral.AstralProgress;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import art.arcane.auram.compat.create.progression.CreationistProgress;
import art.arcane.auram.compat.embers.EmbersProgress;
import art.arcane.auram.compat.enderio.EnderProgress;
import art.arcane.auram.compat.engineer.EngineerProgress;
import art.arcane.auram.compat.extremereactors.ExtremismProgress;
import art.arcane.auram.compat.forging.ForgingProgress;
import art.arcane.auram.compat.imperium.AlterationProgress;
import art.arcane.auram.compat.malum.MalumProgress;
import art.arcane.auram.compat.mekanism.MekanistProgress;
import art.arcane.auram.compat.networking.NetworkingProgress;
import art.arcane.auram.compat.occultism.OccultProgress;
import art.arcane.auram.compat.projecte.EquivalenceProgress;
import art.arcane.auram.compat.satiscraftory.OptimizationProgress;
import art.arcane.auram.compat.storagous.StoragousProgress;
import art.arcane.auram.compat.terramity.AdventuringProgress;
import art.arcane.auram.compat.thaumcraft.ThaumcraftProgress;
import art.arcane.auram.compat.wicken.WickenProgress;
import art.arcane.auram.compat.witchery.WitcheryProgress;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import dev.ftb.mods.ftbquests.quest.TeamData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

import java.util.Set;

final class OriginProgression {
    private static final Set<ResourceLocation> DUNE_GUIDES = Set.of(
            ResourceLocation.fromNamespaceAndPath("auram", "creationist"),
            ResourceLocation.fromNamespaceAndPath("auram", "forging"),
            ResourceLocation.fromNamespaceAndPath("auram", "engineer"),
            ResourceLocation.fromNamespaceAndPath("auram", "optimization"),
            ResourceLocation.fromNamespaceAndPath("auram", "accounting"));

    private static final Set<ResourceLocation> HELL_GUIDES = Set.of(
            ResourceLocation.fromNamespaceAndPath("auram", "demonic"),
            ResourceLocation.fromNamespaceAndPath("auram", "pyrosmith"),
            ResourceLocation.fromNamespaceAndPath("auram", "archival"),
            ResourceLocation.fromNamespaceAndPath("auram", "adventuring"),
            ResourceLocation.fromNamespaceAndPath("auram", "wicken"));

    private static final Set<ResourceLocation> ARCANE_GUIDES = Set.of(
            ResourceLocation.fromNamespaceAndPath("auram", "thaumaturge"),
            ResourceLocation.fromNamespaceAndPath("auram", "elven"),
            ResourceLocation.fromNamespaceAndPath("auram", "arcane"));

    private static final Set<ResourceLocation> UMBRAL_GUIDES = Set.of(
            ResourceLocation.fromNamespaceAndPath("auram", "equivalence"),
            ResourceLocation.fromNamespaceAndPath("auram", "malyk"),
            ResourceLocation.fromNamespaceAndPath("auram", "witchery"),
            ResourceLocation.fromNamespaceAndPath("auram", "wicked"),
            ResourceLocation.fromNamespaceAndPath("auram", "occult"),
            ResourceLocation.fromNamespaceAndPath("auram", "networking"),
            ResourceLocation.fromNamespaceAndPath("auram", "enderneering"));

    private static final Set<ResourceLocation> CLOUD_GUIDES = Set.of(
            ResourceLocation.fromNamespaceAndPath("auram", "apotheology"),
            ResourceLocation.fromNamespaceAndPath("auram", "archmage"),
            ResourceLocation.fromNamespaceAndPath("auram", "nouveoua"),
            ResourceLocation.fromNamespaceAndPath("auram", "astrosorcerer"),
            ResourceLocation.fromNamespaceAndPath("auram", "mekanist"),
            ResourceLocation.fromNamespaceAndPath("auram", "storagous"),
            ResourceLocation.fromNamespaceAndPath("auram", "extremism"));

    private static final Set<ResourceLocation> ARISTOCRAT_GUIDES = Set.of(
            ResourceLocation.fromNamespaceAndPath("auram", "alteration"),
            ResourceLocation.fromNamespaceAndPath("auram", "apotheology"),
            ResourceLocation.fromNamespaceAndPath("auram", "accounting"));

    private OriginProgression() {}

    static void dune(ServerPlayer player) {
        var mods = ModList.get();
        if (mods.isLoaded("create")) CreationistProgress.discover(player);
        if (mods.isLoaded("tconstruct")) ForgingProgress.discover(player);
        if (mods.isLoaded("immersiveengineering")) EngineerProgress.discover(player);
        if (mods.isLoaded("satiscraftory")) OptimizationProgress.discover(player);
        if (mods.isLoaded("toms_storage")) AccountingProgress.discover(player);

        BookLibraryNetwork.grantJournalGuides(player, DUNE_GUIDES);
        if (mods.isLoaded("ftbquests")) Journal.startChapters(player, Journal.DUNE_DISCOVERY_TASKS);
    }

    static void hell(ServerPlayer player) {
        var mods = ModList.get();
        if (mods.isLoaded("bloodmagic")) BloodMagicProgress.discover(player);
        if (mods.isLoaded("embers")) EmbersProgress.discover(player);
        if (mods.isLoaded("arcanearchives")) ArchiveProgress.discover(player);
        if (mods.isLoaded("terramity")) AdventuringProgress.work(player, "discovery", 0, "origin", 0, 0);
        if (mods.isLoaded("hexerei")) WickenProgress.discover(player);

        BookLibraryNetwork.grantJournalGuides(player, HELL_GUIDES);
        if (mods.isLoaded("ftbquests")) Journal.startChapters(player, Journal.HELL_DISCOVERY_TASKS);
    }

    static void arcane(ServerPlayer player) {
        BookLibraryNetwork.grantJournalGuides(player, ARCANE_GUIDES);
        var mods = ModList.get();
        if (!mods.isLoaded("thaumaturge")) return;
        ThaumcraftProgress.startWithThaumonomicon(player);
        if (mods.isLoaded("ftbquests")) Journal.startChapters(player, Journal.THAUMCRAFT_INTRO_TASKS);
    }

    static void umbral(ServerPlayer player) {
        var mods = ModList.get();
        if (mods.isLoaded("projecte")) EquivalenceProgress.discover(player);
        if (mods.isLoaded("malum")) MalumProgress.discover(player);
        if (mods.isLoaded("witchery")) WitcheryProgress.discover(player);
        if (mods.isLoaded("bewitchment")) WickedProgress.discover(player);
        if (mods.isLoaded("occultism")) OccultProgress.discover(player);
        if (mods.isLoaded("ae2")) NetworkingProgress.discover(player);
        if (mods.isLoaded("enderio")) EnderProgress.discover(player);

        BookLibraryNetwork.grantJournalGuides(player, UMBRAL_GUIDES);
        if (mods.isLoaded("ftbquests")) Journal.startChapters(player, Journal.UMBRAL_DISCOVERY_TASKS);
    }

    static void cloud(ServerPlayer player) {
        var mods = ModList.get();
        if (mods.isLoaded("apotheosis")) ApotheologyProgress.discover(player);
        if (mods.isLoaded("arsmagicalegacy")) ArsProgress.discover(player);
        if (mods.isLoaded("ars_nouveau")) NouveauProgress.discover(player);
        if (mods.isLoaded("astralsorcery")) AstralProgress.discover(player);
        if (mods.isLoaded("mekanism")) MekanistProgress.discover(player);
        if (mods.isLoaded("refinedstorage")) StoragousProgress.discover(player);
        if (mods.isLoaded("bigreactors")) ExtremismProgress.work(player, "discovery", 0, "origin", 0, 0);

        BookLibraryNetwork.grantJournalGuides(player, CLOUD_GUIDES);
        if (mods.isLoaded("ftbquests")) Journal.startChapters(player, Journal.CLOUD_DISCOVERY_TASKS);
    }

    static void aristocrat(ServerPlayer player) {
        var mods = ModList.get();
        if (mods.isLoaded("imperium")) AlterationProgress.discover(player);
        if (mods.isLoaded("apotheosis")) ApotheologyProgress.discover(player);
        if (mods.isLoaded("toms_storage")) AccountingProgress.discover(player);

        BookLibraryNetwork.grantJournalGuides(player, ARISTOCRAT_GUIDES);
        if (mods.isLoaded("ftbquests")) Journal.startChapters(player, Journal.ARISTOCRAT_DISCOVERY_TASKS);
    }

    private static final class Journal {
        private static final long[] DUNE_DISCOVERY_TASKS = {
                0x7AB4000000000101L, // Create
                0x7AB0000000000101L, // Tinkers' Construct
                0x7AFC000000000101L, // Immersive Engineering
                0x7B02000000000101L, // Satiscraftory
                0x7AB1000000000101L  // Tom's Simple Storage
        };

        private static final long[] HELL_DISCOVERY_TASKS = {
                0x7A7A000000000101L, // Blood Magic
                0x7A8A000000000101L, // Embers
                0x7AAC000000000101L, // Arcane Archives
                0x7B07000000000101L, // Terramity
                0x7AF9000000000101L  // Hexerei
        };

        private static final long[] THAUMCRAFT_INTRO_TASKS = {
                0x7A4A000000000101L, // Chapter discovery
                0x7A4A000000000201L, // A Glint in the Stone
                0x7A4A000000000301L, // Strange Dreams
                0x7A4A000000000401L  // The Thaumonomicon
        };

        private static final long[] UMBRAL_DISCOVERY_TASKS = {
                0x7B01000000000101L, // ProjectE
                0x7A9A000000000101L, // Malum
                0x7B0A000000000101L, // Witchery
                0x7AB5000000000101L, // Bewitchment
                0x7B00000000000101L, // Occultism
                0x7AFA000000000101L, // Applied Energistics 2
                0x7AAB000000000101L  // Ender IO
        };

        private static final long[] CLOUD_DISCOVERY_TASKS = {
                0x7AB2000000000101L, // Apotheosis
                0x7AAA000000000101L, // Ars Magica Legacy
                0x7AAE000000000101L, // Ars Nouveau
                0x7A5A000000000101L, // Astral Sorcery
                0x7AAF000000000101L, // Mekanism
                0x7AF8000000000101L, // Refined Storage
                0x7B06000000000101L  // Extreme Reactors
        };

        private static final long[] ARISTOCRAT_DISCOVERY_TASKS = {
                0x7AAD000000000101L, // Imperium
                0x7AB2000000000101L, // Apotheosis
                0x7AB1000000000101L  // Tom's Simple Storage
        };

        static void startChapters(ServerPlayer player, long[] discoveryTasks) {
            var file = ServerQuestFile.INSTANCE;
            if (file == null) return;
            var team = TeamData.get(player);
            if (team == null) return;
            for (long id : discoveryTasks) {
                var task = file.getTask(id);
                if (task != null && !team.isCompleted(task)) task.submitTask(team, player);
            }
        }
    }
}
