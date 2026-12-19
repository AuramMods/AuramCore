package art.arcane.auram.origin;

import art.arcane.auramprogression.api.Families;
import art.arcane.auram.books.BookLibraryNetwork;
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
        Families.discover("auram:creationist", player);
        Families.discover("auram:forging", player);
        Families.discover("auram:engineer", player);
        Families.discover("auram:optimization", player);
        Families.discover("auram:accounting", player);

        BookLibraryNetwork.grantJournalGuides(player, DUNE_GUIDES);
        if (mods.isLoaded("ftbquests")) Journal.startChapters(player, Journal.DUNE_DISCOVERY_TASKS);
    }

    static void hell(ServerPlayer player) {
        var mods = ModList.get();
        Families.discover("auram:demonic", player);
        Families.discover("auram:pyrosmith", player);
        Families.discover("auram:archival", player);
        Families.discover("auram:adventuring", player);
        Families.discover("auram:wicken", player);

        BookLibraryNetwork.grantJournalGuides(player, HELL_GUIDES);
        if (mods.isLoaded("ftbquests")) Journal.startChapters(player, Journal.HELL_DISCOVERY_TASKS);
    }

    static void arcane(ServerPlayer player) {
        BookLibraryNetwork.grantJournalGuides(player, ARCANE_GUIDES);
        var mods = ModList.get();
        if (!mods.isLoaded("thaumaturge")) return;
        Families.discover("auram:thaumaturge", player);
        if (mods.isLoaded("ftbquests")) Journal.startChapters(player, Journal.THAUMCRAFT_INTRO_TASKS);
    }

    static void umbral(ServerPlayer player) {
        var mods = ModList.get();
        Families.discover("auram:equivalence", player);
        Families.discover("auram:malyk", player);
        Families.discover("auram:witchery", player);
        Families.discover("auram:wicked", player);
        Families.discover("auram:occult", player);
        Families.discover("auram:networking", player);
        Families.discover("auram:enderneering", player);

        BookLibraryNetwork.grantJournalGuides(player, UMBRAL_GUIDES);
        if (mods.isLoaded("ftbquests")) Journal.startChapters(player, Journal.UMBRAL_DISCOVERY_TASKS);
    }

    static void cloud(ServerPlayer player) {
        var mods = ModList.get();
        Families.discover("auram:apotheology", player);
        Families.discover("auram:archmage", player);
        Families.discover("auram:nouveoua", player);
        Families.discover("auram:astrosorcerer", player);
        Families.discover("auram:mekanist", player);
        Families.discover("auram:storagous", player);
        Families.discover("auram:extremism", player);

        BookLibraryNetwork.grantJournalGuides(player, CLOUD_GUIDES);
        if (mods.isLoaded("ftbquests")) Journal.startChapters(player, Journal.CLOUD_DISCOVERY_TASKS);
    }

    static void aristocrat(ServerPlayer player) {
        var mods = ModList.get();
        Families.discover("auram:alteration", player);
        Families.discover("auram:apotheology", player);
        Families.discover("auram:accounting", player);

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
