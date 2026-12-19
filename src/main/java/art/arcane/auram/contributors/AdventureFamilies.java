package art.arcane.auram.contributors;

import art.arcane.auram.compat.apotheology.ApotheologyMilestoneTask;
import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import art.arcane.auram.compat.aquaculture.FishingMilestoneTask;
import art.arcane.auram.compat.aquaculture.FishingProgress;
import art.arcane.auram.compat.butchery.ButcherMilestoneTask;
import art.arcane.auram.compat.butchery.ButcherProgress;
import art.arcane.auram.compat.chef.ChefMilestoneTask;
import art.arcane.auram.compat.chef.ChefProgress;
import art.arcane.auram.compat.drugs.DrugsMilestoneTask;
import art.arcane.auram.compat.drugs.DrugsProgress;
import art.arcane.auram.compat.imperium.AlterationMilestoneTask;
import art.arcane.auram.compat.imperium.AlterationProgress;
import art.arcane.auram.compat.mysticism.MysticismMilestoneTask;
import art.arcane.auram.compat.mysticism.MysticismProgress;
import art.arcane.auram.compat.nomadictents.NomadicMilestoneTask;
import art.arcane.auram.compat.nomadictents.NomadicProgress;
import art.arcane.auram.compat.terramity.AdventuringMilestoneTask;
import art.arcane.auram.compat.terramity.AdventuringProgress;
import art.arcane.auram.compat.trinkster.TrinksterMilestoneTask;
import art.arcane.auram.compat.trinkster.TrinksterProgress;
import art.arcane.auramprogression.api.Families;
import art.arcane.auramprogression.api.Family;

import java.util.List;

public final class AdventureFamilies {
    private AdventureFamilies() {}

    public static void contribute() {
        Families.add(new Family("auram:alteration", 10, List.of("imperium"),
                AdventureFamilies.class, true, () -> AlterationProgress.install(),
                registrar -> AlterationProgress.register(registrar), () -> AlterationMilestoneTask.register(),
                player -> AlterationProgress.discover(player), Family.NO_PROOF));
        Families.add(new Family("auram:apotheology", 15, List.of("apotheosis"),
                AdventureFamilies.class, true, () -> ApotheologyProgress.install(),
                registrar -> ApotheologyProgress.register(registrar), () -> ApotheologyMilestoneTask.register(),
                player -> ApotheologyProgress.discover(player), Family.NO_PROOF));
        Families.add(new Family("auram:butcher", 20, List.of("butchery"),
                AdventureFamilies.class, true, () -> ButcherProgress.install(),
                registrar -> ButcherProgress.register(registrar), () -> ButcherMilestoneTask.register(),
                Family.NO_DISCOVERY, Family.NO_PROOF));
        Families.add(new Family("auram:mysticism", 22, List.of("mysticalagriculture"),
                AdventureFamilies.class, true, () -> MysticismProgress.install(),
                registrar -> MysticismProgress.register(registrar), () -> MysticismMilestoneTask.register(),
                Family.NO_DISCOVERY, Family.NO_PROOF));
        Families.add(new Family("auram:trinkster", 27, List.of("fancytrinkets"),
                AdventureFamilies.class, true, () -> TrinksterProgress.install(),
                registrar -> TrinksterProgress.register(registrar), () -> TrinksterMilestoneTask.register(),
                Family.NO_DISCOVERY, Family.NO_PROOF));
        Families.add(new Family("auram:chef", 28, List.of("farmersdelight"),
                AdventureFamilies.class, true, () -> ChefProgress.install(),
                registrar -> ChefProgress.register(registrar), () -> ChefMilestoneTask.register(),
                Family.NO_DISCOVERY, Family.NO_PROOF));
        Families.add(new Family("auram:drugs", 35, List.of("psychedelicraft"),
                AdventureFamilies.class, true, () -> DrugsProgress.install(),
                registrar -> DrugsProgress.register(registrar), () -> DrugsMilestoneTask.register(),
                Family.NO_DISCOVERY, (player, proof) -> DrugsProgress.has(player, proof)));
        Families.add(new Family("auram:nomadic", 36, List.of("nomadictents"),
                AdventureFamilies.class, true, () -> NomadicProgress.install(),
                registrar -> NomadicProgress.register(registrar), () -> NomadicMilestoneTask.register(),
                Family.NO_DISCOVERY, Family.NO_PROOF));
        Families.add(new Family("auram:fishing", 40, List.of("aquaculture"),
                AdventureFamilies.class, true, () -> FishingProgress.install(),
                registrar -> FishingProgress.register(registrar), () -> FishingMilestoneTask.register(),
                Family.NO_DISCOVERY, Family.NO_PROOF));
        Families.add(new Family("auram:adventuring", 44, List.of("terramity"),
                AdventureFamilies.class, true, () -> AdventuringProgress.install(),
                registrar -> AdventuringProgress.register(registrar), () -> AdventuringMilestoneTask.register(),
                player -> AdventuringProgress.work(player, "discovery", 0, "origin", 0, 0), (player, proof) -> AdventuringProgress.qualifies(player, proof)));
    }
}
