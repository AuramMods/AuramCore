package art.arcane.auram.compat.adapt;

import art.arcane.adapt.api.AdaptApi;
import art.arcane.adapt.api.addon.AdaptAddon;
import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.asset.AssetBundle;
import art.arcane.adapt.api.player.PlayerProfile;
import art.arcane.adapt.api.policy.AdaptPolicies;
import art.arcane.adapt.api.text.MessageBundle;
import art.arcane.adapt.platform.entity.PlayerRef;
import art.arcane.auram.compat.ars.ArsProgress;
import art.arcane.auram.compat.dimensions.DimensionAdaptations;
import art.arcane.auram.compat.enderio.EnderProgress;
import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import art.arcane.auram.compat.imperium.AlterationProgress;
import art.arcane.auram.compat.arsnouveau.NouveauProgress;
import art.arcane.auram.compat.mekanism.MekanistProgress;
import art.arcane.auram.compat.forging.ForgingProgress;
import art.arcane.auram.compat.accounting.AccountingProgress;
import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import art.arcane.auram.compat.industrialforegoing.progression.IndustrialistProgress;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import art.arcane.auram.compat.draconicevolution.DraconicProgress;
import art.arcane.auram.compat.butchery.ButcherProgress;
import art.arcane.auram.compat.projectred.ElectricianProgress;
import art.arcane.auram.compat.mysticism.MysticismProgress;
import art.arcane.auram.compat.psionic.PsionicProgress;
import art.arcane.auram.compat.integrator.IntegratorProgress;
import art.arcane.auram.compat.pneumatics.PneumaticsProgress;
import art.arcane.auram.compat.nuclear.NuclearProgress;
import art.arcane.auram.compat.trinkster.TrinksterProgress;
import art.arcane.auram.compat.chef.ChefProgress;
import art.arcane.auram.compat.storagous.StoragousProgress;
import art.arcane.auram.compat.wicken.WickenProgress;
import art.arcane.auram.compat.networking.NetworkingProgress;
import art.arcane.auram.compat.arcane.ArcaneProgress;
import art.arcane.auram.compat.engineer.EngineerProgress;
import art.arcane.auram.compat.quantum.QuantumProgress;
import art.arcane.auram.compat.drugs.DrugsProgress;
import art.arcane.auram.compat.nomadictents.NomadicProgress;
import art.arcane.auram.compat.occultism.OccultProgress;
import art.arcane.auram.compat.projecte.EquivalenceProgress;
import art.arcane.auram.compat.satiscraftory.OptimizationProgress;
import art.arcane.auram.compat.aquaculture.FishingProgress;
import art.arcane.auram.compat.naturesaura.NaturistProgress;
import art.arcane.auram.compat.extremereactors.ExtremismProgress;
import art.arcane.auram.compat.terramity.AdventuringProgress;
import art.arcane.auram.compat.theurgy.TheurgyProgress;
import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.auram.compat.thermal.ThermodynamicsProgress;
import art.arcane.auram.compat.rootsclassic.DruidProgress;
import art.arcane.auram.compat.create.progression.CreationistProgress;
import art.arcane.auram.compat.astral.AstralProgress;
import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import art.arcane.auram.compat.botania.BotaniaProgress;
import art.arcane.auram.compat.embers.EmbersProgress;
import art.arcane.auram.compat.malum.MalumProgress;
import art.arcane.auram.compat.quests.AdaptQuestProgress;
import art.arcane.auram.compat.thaumcraft.ThaumcraftProgress;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;

import java.util.UUID;

public final class AuramAdapt {
    private AuramAdapt() {}

    public static void install(boolean questsLoaded, boolean thaumaturgeLoaded, boolean astralLoaded, boolean botaniaLoaded, boolean bloodMagicLoaded, boolean embersLoaded, boolean malumLoaded, boolean arsLoaded, boolean enderIoLoaded, boolean archiveLoaded, boolean imperiumLoaded, boolean nouveauLoaded, boolean mekanismLoaded, boolean tinkersLoaded, boolean tomsLoaded, boolean apotheosisLoaded, boolean industrialForegoingLoaded, boolean createLoaded, boolean bewitchmentLoaded, boolean draconicLoaded, boolean butcheryLoaded, boolean projectRedLoaded, boolean mysticalLoaded, boolean psiLoaded, boolean dynamicsLoaded, boolean pneumaticcraftLoaded, boolean nuclearcraftLoaded, boolean fancyTrinketsLoaded, boolean farmersDelightLoaded, boolean refinedStorageLoaded, boolean hexereiLoaded, boolean ae2Loaded, boolean forbiddenArcanusLoaded, boolean immersiveEngineeringLoaded, boolean qCraftLoaded, boolean psychedelicraftLoaded, boolean nomadicTentsLoaded, boolean occultismLoaded, boolean projectELoaded, boolean satiscraftoryLoaded, boolean aquacultureLoaded, boolean naturesAuraLoaded, boolean rootsClassicLoaded, boolean extremeReactorsLoaded, boolean terramityLoaded, boolean thermalLoaded, boolean theurgyLoaded, boolean witcheryLoaded) {
        AdaptPolicies.suspension(ZeroAdapt::suspended);
        AuramSkills.installAccess();
        AuramXpCurve.install();
        AdaptApi.addons().install(new AdaptAddon() {
            @Override
            public String namespace() {
                return "auram";
            }

            @Override
            public void register(ContentRegistrar registrar) {
                registrar.messages(MessageBundle.builder()
                        .message("insight.description", "Rank I unlocks Jade and reveals health bars above visible creatures. "
                                + "Rank II adds armor. Rank III reveals the rest of the creature's details. "
                                + "Higher ranks extend inspection range. Rank V unlocks "
                                + "weather radar on the map and minimap.")
                        .message("overlay.jade", "Jade Tooltips")
                        .message("overlay.weather-radar", "Weather Radar")
                        .message("overlay.flux-radar", "Flux Radar")
                        .build());
                AuramSkills.registerContent(registrar);
                registrar.listener(new AdaptKnowledgeNetwork.Listener());
                DimensionAdaptations.register(registrar);
                GameplaySkillXp.register(registrar);
                if (questsLoaded) AdaptQuestProgress.register(registrar);
                if (thaumaturgeLoaded) ThaumcraftProgress.register(registrar);
                if (astralLoaded) AstralProgress.register(registrar);
                if (botaniaLoaded) BotaniaProgress.register(registrar);
                if (bloodMagicLoaded) BloodMagicProgress.register(registrar);
                if (embersLoaded) EmbersProgress.register(registrar);
                if (malumLoaded) MalumProgress.register(registrar);
                if (arsLoaded) ArsProgress.register(registrar);
                if (enderIoLoaded) EnderProgress.register(registrar);
                if (archiveLoaded) ArchiveProgress.register(registrar);
                if (imperiumLoaded) AlterationProgress.register(registrar);
                if (nouveauLoaded) NouveauProgress.register(registrar);
                if (mekanismLoaded) MekanistProgress.register(registrar);
                if (tinkersLoaded) ForgingProgress.register(registrar);
                if (tomsLoaded) AccountingProgress.register(registrar);
                if (apotheosisLoaded) ApotheologyProgress.register(registrar);
                if (industrialForegoingLoaded) IndustrialistProgress.register(registrar);
                if (createLoaded) CreationistProgress.register(registrar);
                if (bewitchmentLoaded) WickedProgress.register(registrar);
                if (draconicLoaded) DraconicProgress.register(registrar);
                if (butcheryLoaded) ButcherProgress.register(registrar);
                if (projectRedLoaded) ElectricianProgress.register(registrar);
                if (mysticalLoaded) MysticismProgress.register(registrar);
                if (psiLoaded) PsionicProgress.register(registrar);
                if (dynamicsLoaded) IntegratorProgress.register(registrar);
                if (pneumaticcraftLoaded) PneumaticsProgress.register(registrar);
                if (nuclearcraftLoaded) NuclearProgress.register(registrar);
                if (fancyTrinketsLoaded) TrinksterProgress.register(registrar);
                if (farmersDelightLoaded) ChefProgress.register(registrar);
                if (refinedStorageLoaded) StoragousProgress.register(registrar);
                if (hexereiLoaded) WickenProgress.register(registrar);
                if (ae2Loaded) NetworkingProgress.register(registrar);
                if (forbiddenArcanusLoaded) ArcaneProgress.register(registrar);
                if (immersiveEngineeringLoaded) EngineerProgress.register(registrar);
                if (qCraftLoaded) QuantumProgress.register(registrar);
                if (psychedelicraftLoaded) DrugsProgress.register(registrar);
                if (nomadicTentsLoaded) NomadicProgress.register(registrar);
                if (occultismLoaded) OccultProgress.register(registrar);
                if (projectELoaded) EquivalenceProgress.register(registrar);
                if (satiscraftoryLoaded) OptimizationProgress.register(registrar);
                if (aquacultureLoaded) FishingProgress.register(registrar);
                if (naturesAuraLoaded) NaturistProgress.register(registrar);
                if (rootsClassicLoaded) DruidProgress.register(registrar);
                if (extremeReactorsLoaded) ExtremismProgress.register(registrar);
                if (terramityLoaded) AdventuringProgress.register(registrar);
                if (thermalLoaded) ThermodynamicsProgress.register(registrar);
                if (theurgyLoaded) TheurgyProgress.register(registrar);
                if (witcheryLoaded) WitcheryProgress.register(registrar);
                if (astralLoaded || thaumaturgeLoaded || botaniaLoaded || bloodMagicLoaded || embersLoaded || malumLoaded || arsLoaded || enderIoLoaded || archiveLoaded || imperiumLoaded || nouveauLoaded || mekanismLoaded || tinkersLoaded || tomsLoaded || apotheosisLoaded || industrialForegoingLoaded || createLoaded || bewitchmentLoaded || draconicLoaded || butcheryLoaded || projectRedLoaded || mysticalLoaded || psiLoaded || dynamicsLoaded || pneumaticcraftLoaded || fancyTrinketsLoaded || farmersDelightLoaded || refinedStorageLoaded || hexereiLoaded || ae2Loaded || forbiddenArcanusLoaded || psychedelicraftLoaded || nomadicTentsLoaded || occultismLoaded || projectELoaded || satiscraftoryLoaded || aquacultureLoaded || naturesAuraLoaded || rootsClassicLoaded || extremeReactorsLoaded || terramityLoaded || thermalLoaded || theurgyLoaded || witcheryLoaded) {
                    registrar.assets(AssetBundle.resources(AuramAdapt.class, "adapt-assets/auram"));
                }
            }
        });
    }

    public static PlayerProfile profile(ServerPlayer player) {
        return player instanceof FakePlayer ? null : profile(player.getUUID());
    }

    static PlayerProfile profile(PlayerRef player) {
        return player == null || player.isFakePlayer() ? null : profile(player.uuid());
    }

    private static PlayerProfile profile(UUID player) {
        if (!AdaptApi.isRunning() || AdaptApi.isStopping()) return null;
        return AdaptApi.players().find(player).filter(PlayerProfile::isReady).orElse(null);
    }
}
