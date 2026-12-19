package art.arcane.auram.contributors;

import art.arcane.auram.compat.arcane.ArcaneMilestoneTask;
import art.arcane.auram.compat.arcane.ArcaneProgress;
import art.arcane.auram.compat.arcanearchives.ArchiveMilestoneTask;
import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import art.arcane.auram.compat.ars.ArsMilestoneTask;
import art.arcane.auram.compat.ars.ArsProgress;
import art.arcane.auram.compat.arsnouveau.NouveauMilestoneTask;
import art.arcane.auram.compat.arsnouveau.NouveauProgress;
import art.arcane.auram.compat.astral.AstralMilestoneTask;
import art.arcane.auram.compat.astral.AstralProgress;
import art.arcane.auram.compat.bewitchment.progression.WickedMilestoneTask;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import art.arcane.auram.compat.bloodmagic.BloodMagicMilestoneTask;
import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import art.arcane.auram.compat.botania.BotaniaMilestoneTask;
import art.arcane.auram.compat.botania.BotaniaProgress;
import art.arcane.auram.compat.embers.EmbersMilestoneTask;
import art.arcane.auram.compat.embers.EmbersProgress;
import art.arcane.auram.compat.malum.MalumMilestoneTask;
import art.arcane.auram.compat.malum.MalumProgress;
import art.arcane.auram.compat.naturesaura.NaturistMilestoneTask;
import art.arcane.auram.compat.naturesaura.NaturistProgress;
import art.arcane.auram.compat.occultism.OccultMilestoneTask;
import art.arcane.auram.compat.occultism.OccultProgress;
import art.arcane.auram.compat.rootsclassic.DruidMilestoneTask;
import art.arcane.auram.compat.rootsclassic.DruidProgress;
import art.arcane.auram.compat.thaumcraft.ThaumcraftAspectReward;
import art.arcane.auram.compat.thaumcraft.ThaumcraftProgress;
import art.arcane.auram.compat.thaumcraft.ThaumcraftResearchTask;
import art.arcane.auram.compat.theurgy.TheurgyMilestoneTask;
import art.arcane.auram.compat.theurgy.TheurgyProgress;
import art.arcane.auram.compat.wicken.WickenMilestoneTask;
import art.arcane.auram.compat.wicken.WickenProgress;
import art.arcane.auram.compat.witchery.WitcheryMilestoneTask;
import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.auramprogression.api.Families;
import art.arcane.auramprogression.api.Family;

import java.util.List;

public final class MagicFamilies {
    private MagicFamilies() {}

    public static void contribute() {
        Families.add(new Family("auram:thaumaturge", 1, List.of("thaumaturge"),
                MagicFamilies.class, true, () -> ThaumcraftProgress.install(),
                registrar -> ThaumcraftProgress.register(registrar), () -> { ThaumcraftResearchTask.register(); ThaumcraftAspectReward.register(); },
                player -> ThaumcraftProgress.startWithThaumonomicon(player), (player, proof) -> switch (proof) {
                    case "hasInfused" -> ThaumcraftProgress.hasInfused(player);
                    default -> false;
                }));
        Families.add(new Family("auram:astrosorcerer", 2, List.of("astralsorcery"),
                MagicFamilies.class, true, () -> AstralProgress.install(),
                registrar -> AstralProgress.register(registrar), () -> AstralMilestoneTask.register(),
                player -> AstralProgress.discover(player), (player, proof) -> switch (proof) {
                    case "hasAttuned" -> AstralProgress.hasAttuned(player);
                    case "hasReachedResonance" -> AstralProgress.hasReachedResonance(player);
                    default -> false;
                }));
        Families.add(new Family("auram:elven", 3, List.of("botania"),
                MagicFamilies.class, true, () -> BotaniaProgress.install(),
                registrar -> BotaniaProgress.register(registrar), () -> BotaniaMilestoneTask.register(),
                Family.NO_DISCOVERY, (player, proof) -> switch (proof) {
                    case "hasCraftedRune" -> BotaniaProgress.hasCraftedRune(player);
                    default -> false;
                }));
        Families.add(new Family("auram:demonic", 4, List.of("bloodmagic"),
                MagicFamilies.class, true, () -> BloodMagicProgress.install(),
                registrar -> BloodMagicProgress.register(registrar), () -> BloodMagicMilestoneTask.register(),
                player -> BloodMagicProgress.discover(player), (player, proof) -> switch (proof) {
                    case "hasMadeImbuedSlate" -> BloodMagicProgress.hasMadeImbuedSlate(player);
                    case "altar_tier/2" -> BloodMagicProgress.hasUsedAltarTier(player, 2);
                    case "altar_tier/3" -> BloodMagicProgress.hasUsedAltarTier(player, 3);
                    default -> false;
                }));
        Families.add(new Family("auram:pyrosmith", 5, List.of("embers"),
                MagicFamilies.class, true, () -> EmbersProgress.install(),
                registrar -> EmbersProgress.register(registrar), () -> EmbersMilestoneTask.register(),
                player -> EmbersProgress.discover(player), Family.NO_PROOF));
        Families.add(new Family("auram:malyk", 6, List.of("malum"),
                MagicFamilies.class, true, () -> MalumProgress.install(),
                registrar -> MalumProgress.register(registrar), () -> MalumMilestoneTask.register(),
                player -> MalumProgress.discover(player), Family.NO_PROOF));
        Families.add(new Family("auram:archmage", 7, List.of("arsmagicalegacy"),
                MagicFamilies.class, true, () -> ArsProgress.install(),
                registrar -> ArsProgress.register(registrar), () -> ArsMilestoneTask.register(),
                player -> ArsProgress.discover(player), (player, proof) -> switch (proof) {
                    case "hasAdvancedEtheriumWorkshop" -> ArsProgress.hasAdvancedEtheriumWorkshop(player);
                    case "hasMadeAndCastSpell" -> ArsProgress.hasMadeAndCastSpell(player);
                    default -> false;
                }));
        Families.add(new Family("auram:archival", 9, List.of("arcanearchives"),
                MagicFamilies.class, true, () -> ArchiveProgress.install(),
                registrar -> ArchiveProgress.register(registrar), () -> ArchiveMilestoneTask.register(),
                player -> ArchiveProgress.discover(player), Family.NO_PROOF));
        Families.add(new Family("auram:nouveoua", 11, List.of("ars_nouveau"),
                MagicFamilies.class, true, () -> NouveauProgress.install(),
                registrar -> NouveauProgress.register(registrar), () -> NouveauMilestoneTask.register(),
                player -> NouveauProgress.discover(player), Family.NO_PROOF));
        Families.add(new Family("auram:wicked", 18, List.of("bewitchment"),
                MagicFamilies.class, true, () -> WickedProgress.install(),
                registrar -> WickedProgress.register(registrar), () -> WickedMilestoneTask.register(),
                player -> WickedProgress.discover(player), Family.NO_PROOF));
        Families.add(new Family("auram:wicken", 30, List.of("hexerei"),
                MagicFamilies.class, true, () -> WickenProgress.install(),
                registrar -> WickenProgress.register(registrar), () -> WickenMilestoneTask.register(),
                player -> WickenProgress.discover(player), Family.NO_PROOF));
        Families.add(new Family("auram:arcane", 32, List.of("forbidden_arcanus"),
                MagicFamilies.class, true, () -> ArcaneProgress.install(),
                registrar -> ArcaneProgress.register(registrar), () -> ArcaneMilestoneTask.register(),
                Family.NO_DISCOVERY, Family.NO_PROOF));
        Families.add(new Family("auram:occult", 37, List.of("occultism"),
                MagicFamilies.class, true, () -> OccultProgress.install(),
                registrar -> OccultProgress.register(registrar), () -> OccultMilestoneTask.register(),
                player -> OccultProgress.discover(player), Family.NO_PROOF));
        Families.add(new Family("auram:naturist", 41, List.of("naturesaura"),
                MagicFamilies.class, true, () -> NaturistProgress.install(),
                registrar -> NaturistProgress.register(registrar), () -> NaturistMilestoneTask.register(),
                Family.NO_DISCOVERY, Family.NO_PROOF));
        Families.add(new Family("auram:druid", 42, List.of("rootsclassic"),
                MagicFamilies.class, true, () -> DruidProgress.install(),
                registrar -> DruidProgress.register(registrar), () -> DruidMilestoneTask.register(),
                Family.NO_DISCOVERY, Family.NO_PROOF));
        Families.add(new Family("auram:theurgy", 46, List.of("theurgy"),
                MagicFamilies.class, true, () -> TheurgyProgress.install(),
                registrar -> TheurgyProgress.register(registrar), () -> TheurgyMilestoneTask.register(),
                Family.NO_DISCOVERY, Family.NO_PROOF));
        Families.add(new Family("auram:witchery", 47, List.of("witchery"),
                MagicFamilies.class, true, () -> WitcheryProgress.install(),
                registrar -> WitcheryProgress.register(registrar), () -> WitcheryMilestoneTask.register(),
                player -> WitcheryProgress.discover(player), Family.NO_PROOF));
    }
}
