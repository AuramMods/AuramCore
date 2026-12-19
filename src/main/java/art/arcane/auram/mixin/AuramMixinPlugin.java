package art.arcane.auram.mixin;

import art.arcane.auram.client.launch.LaunchProgress;
import art.arcane.auram.compat.butchery.ButcheryHintSetup;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.FMLPaths;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.io.IOException;
import java.util.List;
import java.util.Set;

public final class AuramMixinPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        boolean electrician = mixinClassName.startsWith("art.arcane.auram.mixin.projectred.");
        boolean mysticism = mixinClassName.startsWith("art.arcane.auram.mixin.mysticism.");
        boolean psionic = mixinClassName.startsWith("art.arcane.auram.mixin.psionic.");
        boolean integrator = mixinClassName.startsWith("art.arcane.auram.mixin.integrator.");
        boolean pneumatics = mixinClassName.startsWith("art.arcane.auram.mixin.pneumatics.");
        boolean nuclear = mixinClassName.startsWith("art.arcane.auram.mixin.nuclear.");
        boolean trinkster = mixinClassName.startsWith("art.arcane.auram.mixin.trinkster.");
        boolean chef = mixinClassName.startsWith("art.arcane.auram.mixin.chef.");
        boolean storagous = mixinClassName.startsWith("art.arcane.auram.mixin.storagous.");
        boolean wicken = mixinClassName.startsWith("art.arcane.auram.mixin.wicken.");
        boolean networking = mixinClassName.startsWith("art.arcane.auram.mixin.networking.");
        boolean arcane = mixinClassName.startsWith("art.arcane.auram.mixin.arcane.")
                && !mixinClassName.endsWith(".FlightTimerOverlayMixin");
        boolean engineer = mixinClassName.startsWith("art.arcane.auram.mixin.engineer.");
        boolean theurgy = mixinClassName.startsWith("art.arcane.auram.mixin.theurgy.");
        boolean witchery = mixinClassName.startsWith("art.arcane.auram.mixin.witchery.");
        boolean thermodynamics = mixinClassName.startsWith("art.arcane.auram.mixin.thermodynamics.");
        boolean adventuring = mixinClassName.startsWith("art.arcane.auram.mixin.adventuring.");
        boolean extremism = mixinClassName.startsWith("art.arcane.auram.mixin.extremism.");
        boolean druid = mixinClassName.startsWith("art.arcane.auram.mixin.druid.");
        boolean naturist = mixinClassName.startsWith("art.arcane.auram.mixin.naturist.");
        boolean fishing = mixinClassName.startsWith("art.arcane.auram.mixin.fishing.");
        boolean optimization = mixinClassName.startsWith("art.arcane.auram.mixin.optimization.");
        boolean equivalence = mixinClassName.startsWith("art.arcane.auram.mixin.projecte.progression.");
        boolean occult = mixinClassName.startsWith("art.arcane.auram.mixin.occult.");
        boolean nomadic = mixinClassName.startsWith("art.arcane.auram.mixin.nomadic.");
        boolean drugs = mixinClassName.startsWith("art.arcane.auram.mixin.drugs.");
        boolean quantum = mixinClassName.startsWith("art.arcane.auram.mixin.quantum.");
        String optionalTarget = witchery ? "art.arcane.witchery.Witchery"
                : (theurgy || thermodynamics) ? targetClassName : adventuring ? "net.mcreator.terramity.TerramityMod" : extremism ? "it.zerono.mods.extremereactors.ExtremeReactors" : druid ? "elucent.rootsclassic.Roots" : naturist ? "de.ellpeck.naturesaura.NaturesAura" : fishing ? "com.teammetallurgy.aquaculture.Aquaculture" : optimization ? "art.arcane.satiscraftory.Satiscraftory" : equivalence ? "moze_intel.projecte.PECore" : occult ? "com.klikli_dev.occultism.Occultism" : nomadic ? "nomadictents.NomadicTents" : drugs ? "ivorius.psychedelicraft.Psychedelicraft" : quantum ? "com.acikek.qcraft.QCraft" : engineer ? targetClassName : arcane ? "com.stal111.forbidden_arcanus.ForbiddenArcanus" : networking ? "appeng.core.AppEng" : wicken ? "net.joefoxe.hexerei.Hexerei" : storagous ? "com.refinedmods.refinedstorage.RS" : chef ? "vectorwing.farmersdelight.FarmersDelight" : trinkster ? "com.mcjty.fancytrinkets.FancyTrinkets" : nuclear ? "nc.NuclearCraft" : pneumatics ? "me.desht.pneumaticcraft.PneumaticCraftRepressurized" : integrator ? "org.cyclops.integrateddynamics.IntegratedDynamics" : psionic ? "vazkii.psi.common.Psi" : mysticism ? "com.blakebr0.mysticalagriculture.MysticalAgriculture" : electrician
                ? mixinClassName.endsWith(".MenuClickMixin") ? "mrtjp.projectred.core.ProjectRedCore" : targetClassName
                : optionalTarget(mixinClassName);
        if (mixinClassName.startsWith("art.arcane.auram.mixin.imperium.")) optionalTarget = targetClassName;
        if (optionalTarget == null) return true;
        try {
            var provider = MixinService.getService().getBytecodeProvider();
            if (mixinClassName.startsWith("art.arcane.auram.mixin.thaumaturge.Adapt")
                    || mixinClassName.startsWith("art.arcane.auram.mixin.astral.")
                    || isElvenMixin(mixinClassName)
                    || mixinClassName.startsWith("art.arcane.auram.mixin.bloodmagic.")
                    || mixinClassName.startsWith("art.arcane.auram.mixin.embers.")
                    || mixinClassName.startsWith("art.arcane.auram.mixin.malum.progression.")
                    || isArsProgressionMixin(mixinClassName)
                    || isEnderIoProgressionMixin(mixinClassName)
                    || isArchiveMixin(mixinClassName)
                    || isNouveauMixin(mixinClassName)
                    || isMekanistMixin(mixinClassName)
                    || isForgingMixin(mixinClassName)
                    || isAccountingMixin(mixinClassName)
                    || isApotheologyMixin(mixinClassName)
                    || isIndustrialistMixin(mixinClassName)
                    || isCreationistMixin(mixinClassName)
                    || isWickedMixin(mixinClassName)
                    || isDraconicMixin(mixinClassName)
                    || isButcherMixin(mixinClassName) || electrician || mysticism || psionic || integrator || pneumatics || nuclear || trinkster || chef || storagous || wicken || networking || arcane || engineer || quantum || drugs || nomadic || occult || equivalence || optimization || fishing || naturist || druid || extremism || adventuring || thermodynamics || theurgy || witchery) {
                provider.getClassNode("art.arcane.adapt.api.AdaptApi");
            }
            if ((mysticism || psionic || integrator || pneumatics || nuclear || trinkster || chef || storagous || wicken || networking || arcane || extremism || adventuring)
                    && !optionalTarget.equals(targetClassName)) {
                provider.getClassNode(targetClassName);
            }
            provider.getClassNode(optionalTarget);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + optionalTarget, e);
        }
    }

    private static boolean isElvenMixin(String mixinClassName) {
        return (mixinClassName.startsWith("art.arcane.auram.mixin.botania.") && mixinClassName.endsWith("XpMixin"))
                || mixinClassName.equals("art.arcane.auram.mixin.botania.ApothecaryCraftMixin")
                || mixinClassName.equals("art.arcane.auram.mixin.botania.RunicCraftMixin")
                || mixinClassName.equals("art.arcane.auram.mixin.botania.AlfheimOpeningMixin")
                || mixinClassName.equals("art.arcane.auram.mixin.botania.ManasteelArmorWearMixin");
    }

    private static boolean isArsProgressionMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.arsmagicalegacy.progression.");
    }

    private static boolean isEnderIoProgressionMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.enderio.progression.");
    }

    private static boolean isArchiveMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.arcanearchives.");
    }

    private static boolean isNouveauMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.arsnouveau.");
    }

    private static boolean isMekanistMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.mekanism.progression.");
    }

    private static boolean isForgingMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.tconstruct.progression.");
    }

    private static boolean isAccountingMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.tomsstorage.progression.");
    }

    private static boolean isApotheologyMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.apotheosis.progression.");
    }

    private static boolean isIndustrialistMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.industrialforegoing.progression.");
    }

    private static boolean isCreationistMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.create.progression.");
    }

    private static boolean isButcherMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.butchery.");
    }

    private static boolean isDraconicMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.draconicevolution.");
    }

    private static boolean isWickedMixin(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.bewitchment.progression.");
    }

    private static String optionalTarget(String mixinClassName) {
        if (mixinClassName.equals("art.arcane.auram.mixin.naturesaura.HudEquipmentMixin")) return "de.ellpeck.naturesaura.events.ClientEvents";
        if (isWickedMixin(mixinClassName)) return "moriyashiine.bewitchment.common.Bewitchment";
        if (isDraconicMixin(mixinClassName)) return "com.brandon3055.draconicevolution.DraconicEvolution";
        if (isButcherMixin(mixinClassName)) return "net.mcreator.butchery.ButcheryMod";
        if (isCreationistMixin(mixinClassName)) return "com.simibubi.create.Create";
        if (isIndustrialistMixin(mixinClassName)) return "com.buuz135.industrial.IndustrialForegoing";
        if (isApotheologyMixin(mixinClassName)) return "dev.shadowsoffire.apotheosis.Apotheosis";
        if (isAccountingMixin(mixinClassName)) return "com.tom.storagemod.StorageMod";
        if (isForgingMixin(mixinClassName)) return "slimeknights.tconstruct.TConstruct";
        if (isMekanistMixin(mixinClassName)) {
            return "mekanism.common.Mekanism";
        }
        if (isNouveauMixin(mixinClassName)) {
            return "com.hollingsworth.arsnouveau.ArsNouveau";
        }
        if (isArchiveMixin(mixinClassName)) {
            return "com.aranaira.arcanearchives.ArcaneArchives";
        }
        if (isEnderIoProgressionMixin(mixinClassName)) {
            return "com.enderio.enderio.foundation.block.entity.MachineBlockEntity";
        }
        if (isArsProgressionMixin(mixinClassName)) {
            return "com.github.minecraftschurlimods.arsmagicalegacy.api.ArsMagicaAPI";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.bloodmagic.")) {
            return "wayoftime.bloodmagic.common.item.BloodMagicItems";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.embers.")) return "com.rekindled.embers.RegistryManager";
        if (mixinClassName.startsWith("art.arcane.auram.mixin.malum.progression.")) return "com.sammy.malum.registry.common.item.ItemRegistry";
        if (isElvenMixin(mixinClassName)) return "vazkii.botania.common.item.BotaniaItems";
        if (mixinClassName.startsWith("art.arcane.auram.mixin.astral.")) {
            return "hellfirepvp.astralsorcery.common.research.ResearchManager";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.thaumaturge.Adapt")) {
            return "com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess";
        }

        // Some mixins depend on a second mod or target vanilla classes directly.
        return switch (mixinClassName) {
            case "art.arcane.auram.mixin.arcane.FlightTimerOverlayMixin" ->
                    "com.stal111.forbidden_arcanus.client.gui.overlay.FlightTimerOverlay";
            case "art.arcane.auram.mixin.chat.ChatHeadsMixin" -> "dzwdz.chat_heads.ChatHeads";
            case "art.arcane.auram.mixin.jade.AristocratToolHintMixin" -> "snownee.jade.impl.BlockAccessorClientHandler";
            case "art.arcane.auram.mixin.supplementaries.CartographerPreviewMixin",
                    "art.arcane.auram.mixin.supplementaries.AdventurerMapPreviewMixin" ->
                    "jeresources.collection.TradeList";
            case "art.arcane.auram.mixin.ftbessentials.OriginTeleportMixin" -> "dev.ftb.mods.ftbessentials.util.TeleportPos";
            default -> null;
        };
    }

    @Override
    public void onLoad(String mixinPackage) {
        if (FMLLoader.getDist() == Dist.CLIENT) {
            LaunchProgress.start(FMLPaths.GAMEDIR.get());
        } else {
            LaunchProgress.startServer(FMLPaths.GAMEDIR.get(), false);
        }
    }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) { }
    @Override public List<String> getMixins() { return null; }
    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        if (mixinClassName.equals("art.arcane.auram.mixin.butcheryhud.HintHandlerMixin")) {
            ButcheryHintSetup.moveIntoDrawBranch(targetClass);
        }
    }
    @Override public void postApply(String target, ClassNode node, String name, IMixinInfo info) { }
}
