package art.arcane.auram.mixin;

import art.arcane.auram.client.launch.LaunchProgress;
import art.arcane.auram.compat.adapt.AdaptHookCheck;
import art.arcane.auram.compat.butchery.ButcheryHintSetup;
import art.arcane.auram.compat.butchery.InventoryContainsHooks;
import art.arcane.auram.compat.horizon.DrawnGroundTransform;
import art.arcane.auram.compat.citadel.FluidLayerEventSkip;
import art.arcane.auram.compat.softimprints.SnapshotBoxFinite;
import com.bawnorton.mixinsquared.adjuster.MixinAnnotationAdjusterRegistrar;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.FMLPaths;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.io.IOException;
import java.util.List;
import java.util.Set;

public final class AuramMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("Auram");
    // Adapt hooks that only change how Adapt looks or when it applies edits. One that no longer matches Adapt is
    // left out with a warning; every other Adapt hook stays required.
    private static final Set<String> SOFT_ADAPT_HOOKS = Set.of(
            "art.arcane.auram.mixin.adapt.AdaptBookBandMixin",
            "art.arcane.auram.mixin.adapt.AdaptBookClipMixin",
            "art.arcane.auram.mixin.adapt.AdaptBookDressingMixin",
            "art.arcane.auram.mixin.adapt.AdaptBookLayoutMixin",
            "art.arcane.auram.mixin.adapt.AdaptBookScreenMixin",
            "art.arcane.auram.mixin.adapt.AdaptHudPaintMixin",
            "art.arcane.auram.mixin.adapt.AdaptOverviewKitMixin",
            "art.arcane.auram.mixin.adapt.AdaptOverviewPopoverMixin",
            "art.arcane.auram.mixin.adapt.AdaptOverviewSearchMixin",
            "art.arcane.auram.mixin.adapt.AdaptProgressColorsMixin",
            "art.arcane.auram.mixin.adapt.AdaptSkillAccentMixin",
            "art.arcane.auram.mixin.adapt.AdaptTrackerTintMixin",
            "art.arcane.auram.mixin.adapt.AdaptThemedBookMixin",
            "art.arcane.auram.mixin.adapt.AdaptThemeKitMixin",
            "art.arcane.auram.mixin.adapt.AdaptToastWidgetMixin",
            "art.arcane.auram.mixin.adapt.AdaptTooltipPaletteMixin",
            "art.arcane.auram.mixin.adapt.AdaptUiRampMixin",
            "art.arcane.auram.mixin.adapt.AdaptUiThemeMixin");

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.equals("art.arcane.auram.mixin.clientmodel.StaticElementsMixin")
                || mixinClassName.equals("art.arcane.auram.mixin.clientmodel.StaticFaceBakeryMixin")) {
            String mode = System.getProperty("auram.staticModelCache", "off");
            return mode.equals("on") || mode.equals("verify");
        }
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
        boolean projecte = mixinClassName.startsWith("art.arcane.auram.mixin.projecte.");
        boolean equivalence = mixinClassName.startsWith("art.arcane.auram.mixin.projecte.progression.");
        boolean occult = mixinClassName.startsWith("art.arcane.auram.mixin.occult.");
        boolean nomadic = mixinClassName.startsWith("art.arcane.auram.mixin.nomadic.");
        boolean drugs = mixinClassName.startsWith("art.arcane.auram.mixin.drugs.");
        boolean quantum = mixinClassName.startsWith("art.arcane.auram.mixin.quantum.");
        String optionalTarget = witchery ? "art.arcane.witchery.Witchery"
                : (theurgy || thermodynamics) ? targetClassName : adventuring ? "net.mcreator.terramity.TerramityMod" : extremism ? "it.zerono.mods.extremereactors.ExtremeReactors" : druid ? "elucent.rootsclassic.Roots" : naturist ? "de.ellpeck.naturesaura.NaturesAura" : fishing ? "com.teammetallurgy.aquaculture.Aquaculture" : optimization ? "art.arcane.satiscraftory.Satiscraftory" : projecte ? "moze_intel.projecte.PECore" : occult ? "com.klikli_dev.occultism.Occultism" : nomadic ? "nomadictents.NomadicTents" : drugs ? "ivorius.psychedelicraft.Psychedelicraft" : quantum ? "com.acikek.qcraft.QCraft" : engineer ? targetClassName : arcane ? "com.stal111.forbidden_arcanus.ForbiddenArcanus" : networking ? "appeng.core.AppEng" : wicken ? "net.joefoxe.hexerei.Hexerei" : storagous ? "com.refinedmods.refinedstorage.RS" : chef ? "vectorwing.farmersdelight.FarmersDelight" : trinkster ? "com.mcjty.fancytrinkets.FancyTrinkets" : nuclear ? "nc.NuclearCraft" : pneumatics ? "me.desht.pneumaticcraft.PneumaticCraftRepressurized" : integrator ? "org.cyclops.integrateddynamics.IntegratedDynamics" : psionic ? "vazkii.psi.common.Psi" : mysticism ? "com.blakebr0.mysticalagriculture.MysticalAgriculture" : electrician
                ? mixinClassName.endsWith(".MenuClickMixin") ? "mrtjp.projectred.core.ProjectRedCore" : targetClassName
                : optionalTarget(mixinClassName);
        if (mixinClassName.startsWith("art.arcane.auram.mixin.imperium.")
                || mixinClassName.startsWith("art.arcane.auram.mixin.controllable.")) optionalTarget = targetClassName;
        if (mixinClassName.startsWith("art.arcane.auram.mixin.reactors.")) optionalTarget = targetClassName;
        if (optionalTarget == null) return true;
        try {
            var provider = MixinService.getService().getBytecodeProvider();
            if (mixinClassName.equals("art.arcane.auram.mixin.thaumaturge.RegistryBlockEntityBridgeMixin")) {
                provider.getClassNode("net.nikdo53.neobackports.extensions.IBlockEntityExtension");
            }
            if (mixinClassName.equals("art.arcane.auram.mixin.fbp.MultipartParticlesMixin")) {
                provider.getClassNode("codechicken.multipart.block.BlockMultipart");
            }
            if (mixinClassName.endsWith(".FuelRodRadiationMixin") || mixinClassName.endsWith(".EmcHeatRadiationMixin")) {
                provider.getClassNode("nc.radiation.ChunkRadiationSource");
            }
            if (mixinClassName.startsWith("art.arcane.auram.mixin.thaumaturge.Adapt")
                    || mixinClassName.startsWith("art.arcane.auram.mixin.astral.")
                    || mixinClassName.equals("art.arcane.auram.mixin.insight.JadeEntityTooltipMixin")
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
            if ((isWaystoneBridge(mixinClassName) || mixinClassName.startsWith("art.arcane.auram.mixin.felling.")
                    || mixinClassName.startsWith("art.arcane.auram.mixin.questadapt.") || mysticism || psionic || integrator || pneumatics || nuclear || trinkster || chef || storagous || wicken || networking || arcane || extremism || adventuring)
                    && !optionalTarget.equals(targetClassName)) {
                provider.getClassNode(targetClassName);
            }
            if (mixinClassName.equals("art.arcane.auram.mixin.weather.AtumStormFogMixin")
                    || mixinClassName.equals("art.arcane.auram.mixin.thaumaturge.FluxRiftRendererMixin")
                    || mixinClassName.equals("art.arcane.auram.mixin.thaumaturge.EldritchObeliskRendererMixin")) {
                provider.getClassNode("net.irisshaders.iris.api.v0.IrisApi");
            }
            ClassNode dependency = provider.getClassNode(optionalTarget);
            if (mixinClassName.equals("art.arcane.auram.mixin.psychedelicraft.JeiFluidFocusMixin")) {
                return dependency.methods.stream().noneMatch(method ->
                        method.name.equals("createFocusLink") && method.desc.equals("(Ljava/util/Collection;)V"));
            }
            if (SOFT_ADAPT_HOOKS.contains(mixinClassName)) {
                String mismatch = AdaptHookCheck.mismatch(provider.getClassNode(mixinClassName),
                        provider.getClassNode(targetClassName), AuramMixinPlugin::classNode);
                if (mismatch != null) {
                    LOGGER.warn("Skipping {}: {}", mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1), mismatch);
                    return false;
                }
            }
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + optionalTarget, e);
        }
    }

    private static ClassNode classNode(String name) {
        try {
            return MixinService.getService().getBytecodeProvider().getClassNode(name);
        } catch (ClassNotFoundException | IOException e) {
            return null;
        }
    }

    private static boolean isWaystoneBridge(String mixinClassName) {
        return mixinClassName.startsWith("art.arcane.auram.mixin.waystones.")
                || mixinClassName.startsWith("art.arcane.auram.mixin.ftbessentials.Waystone")
                || mixinClassName.equals("art.arcane.auram.mixin.ftbchunks.WaystoneMapIconsMixin");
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
        if (mixinClassName.startsWith("art.arcane.auram.mixin.citadel.")) return "com.github.alexthe666.citadel.client.event.EventGetFluidRenderType";
        if (mixinClassName.endsWith(".ShoulderSwayMixin")) return "com.github.exopandora.shouldersurfing.api.client.Perspective";
        if (mixinClassName.endsWith(".ProjectRedGripMixin")) return "de.bene2212.holdmyitems.Holdmyitems";
        if (mixinClassName.startsWith("art.arcane.auram.mixin.midnight.Ladder")) {
            return "com.crypticmushroom.minecraft.midnight.Midnight";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.lodestone.")) return "team.lodestar.lodestone.handlers.RenderHandler";
        if (mixinClassName.equals("art.arcane.auram.mixin.lantern.WorldSliceMixin")) return "dev.rilith.swinginglanterns.client.util.ClientLanternChainHelper";
        if (mixinClassName.equals("art.arcane.auram.mixin.naturesaura.HudEquipmentMixin")) return "de.ellpeck.naturesaura.events.ClientEvents";
        if (mixinClassName.startsWith("art.arcane.auram.mixin.horizon.")) return "fr.clixmods.livinghorizon.render.impostor.GlBake";
        if (mixinClassName.startsWith("art.arcane.auram.mixin.itemparticles.")) return "net.lopymine.itp.family.generation.batch.ItemRenderBatcher";
        if (mixinClassName.endsWith(".EmberDepthMixin") || mixinClassName.endsWith(".ParticleQueues")) {
            return "com.rekindled.embers.EmbersClientEvents";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.fallingtrees.")) return "me.adda.enhanced_falling_trees.trees.DefaultTree";
        if (mixinClassName.startsWith("art.arcane.auram.mixin.chunky.")) return "org.popcraft.chunky.Chunky";
        if (mixinClassName.startsWith("art.arcane.auram.mixin.astraldimension.")) {
            return "net.mcreator.astraldimension.world.features.StructureFeature";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.iceandfire.")) {
            return "com.github.alexthe666.iceandfire.world.gen.WorldGenMyrmexHive";
        }
        if (mixinClassName.endsWith(".LegacyPatchouliBookMixin")) {
            return "vazkii.patchouli.common.book.BookRegistry";
        }
        if (mixinClassName.endsWith(".DeferTitleShaderPipelineMixin")) {
            return "net.irisshaders.iris.Iris";
        }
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
        if (mixinClassName.startsWith("art.arcane.auram.mixin.skillassign.")) {
            return "art.arcane.adapt.api.AdaptApi";
        }
        if (mixinClassName.equals("art.arcane.auram.mixin.chunkactivity.ActivityWindowMixin")) {
            return "toni.chunkactivitytracker.data.ChunkActivityMap";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.derenderpatcher.BlissTool")
                || mixinClassName.equals("art.arcane.auram.mixin.derenderpatcher.BufferClassificationMixin")
                || mixinClassName.equals("art.arcane.auram.mixin.derenderpatcher.PipelineReloadMixin")
                || mixinClassName.equals("art.arcane.auram.mixin.derenderpatcher.ShaderCompatAccess")) {
            return "com.derenderpatcher.compat.ShaderCompat";
        }
        if (mixinClassName.equals("art.arcane.auram.mixin.weather.TwilightWeatherRendererMixin")) {
            return "twilightforest.client.renderer.TFWeatherRenderer";
        }
        if (mixinClassName.equals("art.arcane.auram.mixin.weather.AtumStormFogMixin")) {
            return "com.teammetallurgy.atum.client.ClientEvents";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.vapor.")
                || mixinClassName.startsWith("art.arcane.auram.mixin.weather.Iris")) {
            return "net.irisshaders.iris.api.v0.IrisApi";
        }
        if (mixinClassName.equals("art.arcane.auram.mixin.thaumaturge.RegistryBlockEntityBridgeMixin")) {
            return "com.leclowndu93150.thaumaturge.content.blockentity.RegistryBlockEntity";
        }
        if (mixinClassName.equals("art.arcane.auram.mixin.thaumaturge.AtmosphericFluxMixin")) {
            return "com.leclowndu93150.thaumaturge.content.aura.AuraTickHandler";
        }
        if (mixinClassName.equals("art.arcane.auram.mixin.thaumaturge.FluxRiftRendererMixin")) {
            return "com.leclowndu93150.thaumaturge.client.entity.FluxRiftRenderer";
        }
        if (mixinClassName.equals("art.arcane.auram.mixin.thaumaturge.EldritchObeliskRendererMixin")) {
            return "com.leclowndu93150.thaumaturge.client.render.blockentity.EldritchObeliskRenderer";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.thaumaturge.") && mixinClassName.endsWith("VaporMixin")) {
            return "com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.thaumaturge.Adapt")) {
            return "com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess";
        }
        if (mixinClassName.equals("art.arcane.auram.mixin.tconstruct.BlissCastingPreviewMixin")) {
            return "net.irisshaders.iris.uniforms.CapturedRenderingState";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.tconstruct.")) {
            return "slimeknights.tconstruct.smeltery.block.entity.HeaterBlockEntity";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.mekanism.Rf")) {
            return "mekanism.common.content.network.EnergyNetwork";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.journeymap.")) {
            return "journeymap.client.JourneymapClient";
        }
        if (mixinClassName.equals("art.arcane.auram.mixin.ftbchunks.RestrictedClaimMixin")) {
            return "dev.ftb.mods.ftbchunks.data.ChunkTeamDataImpl";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.ftbchunks.")) {
            return "dev.ftb.mods.ftbchunks.client.FTBChunksClient";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.customnetherportals.")) {
            return "com.leclowndu93150.custom_nether_portals.mixin.PortalForcerMixin";
        }

        if (mixinClassName.startsWith("art.arcane.auram.mixin.waystones.")) {
            return "dev.ftb.mods.ftbessentials.util.SavedTeleportManager";
        }
        if (mixinClassName.startsWith("art.arcane.auram.mixin.ftbessentials.Waystone")) {
            return "net.blay09.mods.waystones.core.WaystoneManager";
        }
        // Some mixins depend on a second mod or target vanilla classes directly.
        return switch (mixinClassName) {
            case "art.arcane.auram.mixin.arcane.FlightTimerOverlayMixin" ->
                    "com.stal111.forbidden_arcanus.client.gui.overlay.FlightTimerOverlay";
            case "art.arcane.auram.mixin.projecte.UnitFractionArithmeticMixin" -> "moze_intel.projecte.PECore";
            case "art.arcane.auram.mixin.mekanism.WindGeneratorWeatherMixin" ->
                    "mekanism.generators.common.tile.TileEntityWindGenerator";
            case "art.arcane.auram.mixin.mekanism.EnergyCubeShadowMixin" ->
                    "mekanism.client.render.tileentity.RenderEnergyCube";
            case "art.arcane.auram.mixin.mekanism.WindGeneratorScreenWeatherMixin" ->
                    "mekanism.generators.client.gui.GuiWindGenerator";
            case "art.arcane.auram.mixin.immersiveengineering.WindmillWeatherMixin" ->
                    "blusunrize.immersiveengineering.common.blocks.wooden.WindmillBlockEntity";
            case "art.arcane.auram.mixin.createnewage.GeneratorCoilOutputMixin" ->
                    "org.antarcticgardens.cna.content.electricity.generation.coil.GeneratorCoilBlockEntity";
            case "art.arcane.auram.mixin.createaddition.AlternatorBalanceMixin" ->
                    "com.mrh0.createaddition.blocks.alternator.AlternatorBlockEntity";
            case "art.arcane.auram.mixin.create.WindmillWeatherMixin" ->
                    "com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity";
            case "art.arcane.auram.mixin.chat.ChatHeadsMixin" -> "dzwdz.chat_heads.ChatHeads";
            case "art.arcane.auram.mixin.jei.JeiStaticItemHintMixin" -> "mezz.jei.common.util.SafeIngredientUtil";
            case "art.arcane.auram.mixin.jei.ModernFixSearchRevisionMixin" ->
                    "org.embeddedt.modernfix.searchtree.JEIBackedSearchTree";
            case "art.arcane.auram.mixin.ftbquests.ServerQuestDefinitionsMixin" ->
                    "dev.ftb.mods.ftbquests.quest.ServerQuestFile";
            case "art.arcane.auram.mixin.ftbquests.PackedQuestDefinitionsMixin" ->
                    "dev.ftb.mods.ftbquests.quest.BaseQuestFile";
            case "art.arcane.auram.mixin.questadapt.QuestRewardClaimMixin" ->
                    "dev.ftb.mods.ftbquests.quest.TeamData";
            case "art.arcane.auram.mixin.questadapt.QuestRewardOwnershipMixin" ->
                    "dev.ftb.mods.ftbquests.quest.reward.Reward";
            case "art.arcane.auram.mixin.questadapt.DimensionChapterVisibilityMixin" ->
                    "dev.ftb.mods.ftbquests.quest.Chapter";
            case "art.arcane.auram.mixin.felling.PlayerTreeCutMixin", "art.arcane.auram.mixin.felling.TreeRemovalMixin" ->
                    "art.arcane.adapt.content.skill.SkillAxes";
            case "art.arcane.auram.mixin.felling.BrimwoodTreeMixin" ->
                    "me.adda.enhanced_falling_trees.trees.DefaultTree";
            case "art.arcane.auram.mixin.adapt.DiscoveryInsightMixin" ->
                    "art.arcane.adapt.content.adaptation.discovery.DiscoveryInsight";
            case "art.arcane.auram.mixin.adapt.InsightHudMixin" -> "art.arcane.adapt.client.insight.InsightHud";
            case "art.arcane.auram.mixin.jade.AristocratToolHintMixin" -> "snownee.jade.impl.BlockAccessorClientHandler";
            case "art.arcane.auram.mixin.jade.JadeOverlayMixin" -> "snownee.jade.overlay.OverlayRenderer";
            case "art.arcane.auram.mixin.insight.JadeEntityTooltipMixin" -> "snownee.jade.impl.EntityAccessorClientHandler";
            case "art.arcane.auram.mixin.insight.NeatHealthBarMixin" -> "vazkii.neat.HealthBarRenderer";
            case "art.arcane.auram.mixin.adapt.AdaptScreenAccess", "art.arcane.auram.mixin.adapt.AdaptScreenMixin" ->
                    "art.arcane.adapt.client.screen.AdaptScreen";
            case "art.arcane.auram.mixin.adapt.AdaptSkillsAccess" -> "art.arcane.adapt.client.screen.SkillsScreen";
            case "art.arcane.auram.mixin.adapt.AdaptSkillProgressionMixin" -> "art.arcane.adapt.client.screen.SkillScreen";
            case "art.arcane.auram.mixin.adapt.AdaptOverviewKitMixin",
                    "art.arcane.auram.mixin.adapt.AdaptTooltipPaletteMixin" -> "art.arcane.adapt.client.ui.kit.KitScreen";
            case "art.arcane.auram.mixin.adapt.AdaptOverviewPopoverMixin" -> "art.arcane.adapt.client.ui.kit.Popover";
            case "art.arcane.auram.mixin.adapt.AdaptOverviewSearchMixin" -> "art.arcane.adapt.client.ui.kit.TextField";
            case "art.arcane.auram.mixin.adapt.AdaptUiThemeMixin" -> "art.arcane.adapt.client.ui.kit.UiTheme";
            case "art.arcane.auram.mixin.adapt.AdaptUiRampMixin" -> "art.arcane.adapt.client.ui.kit.UiRamp";
            case "art.arcane.auram.mixin.adapt.AdaptBookLayoutMixin" -> "art.arcane.adapt.client.screen.AdaptScreen";
            case "art.arcane.auram.mixin.adapt.AdaptBookScreenMixin" -> "art.arcane.adapt.client.ui.MinecraftUiScreen";
            case "art.arcane.auram.mixin.adapt.AdaptBookClipMixin" -> "art.arcane.adapt.client.ui.kit.KitScreen";
            case "art.arcane.auram.mixin.adapt.AdaptBookDressingMixin" -> "art.arcane.adapt.client.theme.Dressing";
            case "art.arcane.auram.mixin.adapt.AdaptBookBandMixin" -> "art.arcane.adapt.client.theme.BandStage";
            case "art.arcane.auram.mixin.adapt.AdaptThemedBookMixin" -> "art.arcane.adapt.client.theme.ThemedBook";
            case "art.arcane.auram.mixin.adapt.AdaptThemeKitMixin" -> "art.arcane.adapt.client.theme.ThemeKit";
            case "art.arcane.auram.mixin.adapt.AdaptSkillAccentMixin" -> "art.arcane.adapt.client.screen.Palette";
            case "art.arcane.auram.mixin.adapt.AdaptProgressColorsMixin" -> "art.arcane.adapt.client.ui.kit.ProgressBar";
            case "art.arcane.auram.mixin.adapt.AdaptToastLookMixin" -> "art.arcane.adapt.client.hud.ToastLook";
            case "art.arcane.auram.mixin.adapt.AdaptToastWidgetMixin" -> "art.arcane.adapt.client.hud.ToastWidget";
            case "art.arcane.auram.mixin.adapt.AdaptTrackerTintMixin" -> "art.arcane.adapt.client.hud.SkillTrackerWidget";
            case "art.arcane.auram.mixin.adapt.AdaptHudPaintMixin" -> "art.arcane.adapt.client.hud.HudPaint";
            case "art.arcane.auram.mixin.darkmodeeverywhere.AdaptOverviewContrastMixin" ->
                    "com.buuz135.darkmodeeverywhere.ClientProxy";
            case "art.arcane.auram.mixin.ftbessentials.HomeManagerAccess" ->
                    "dev.ftb.mods.ftbessentials.util.SavedTeleportManager$HomeManager";
            case "art.arcane.auram.mixin.ftbessentials.SavedTeleportManagerAccess",
                    "art.arcane.auram.mixin.ftbessentials.SavedTeleportManagerSyncMixin" ->
                    "dev.ftb.mods.ftbessentials.util.SavedTeleportManager";
            case "art.arcane.auram.mixin.menu.FtbJournalNavigationMixin" ->
                    "dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen";
            case "art.arcane.auram.mixin.menu.FtbJournalPanelMixin" ->
                    "dev.ftb.mods.ftbquests.client.gui.quests.QuestPanel";
            case "art.arcane.auram.mixin.menu.FtbJournalLayoutMixin" ->
                    "dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen";
            case "art.arcane.auram.mixin.menu.FtbSocialLayoutMixin",
                 "art.arcane.auram.mixin.menu.FtbSocialPageMixin",
                 "art.arcane.auram.mixin.menu.FtbScreenFocusAccess" ->
                    "dev.ftb.mods.ftbteams.client.gui.MyTeamScreen";
            case "art.arcane.auram.mixin.menu.FtbSocialChatBoxMixin" ->
                    "dev.ftb.mods.ftbteams.client.gui.MyTeamScreen$ChatBox";
            case "art.arcane.auram.mixin.menu.FtbSocialChatPanelMixin" ->
                    "dev.ftb.mods.ftbteams.client.gui.MyTeamScreen$ChatPanel";
            case "art.arcane.auram.mixin.menu.FtbSidebarButtonMixin" ->
                    "dev.ftb.mods.ftblibrary.sidebar.SidebarButton";
            case "art.arcane.auram.mixin.supplementaries.CartographerPreviewMixin",
                    "art.arcane.auram.mixin.supplementaries.AdventurerMapPreviewMixin" ->
                    "jeresources.collection.TradeList";
            case "art.arcane.auram.mixin.cyclic.JeiCraftingRegistrationMixin",
                    "art.arcane.auram.mixin.industrialforegoing.StoneWorkCraftingLookupMixin",
                    "art.arcane.auram.mixin.industrialforegoing.StoneWorkRecipeRegistrationMixin",
                    "art.arcane.auram.mixin.jerm.JeiRepairIngredientsMixin",
                    "art.arcane.auram.mixin.mekanism.JeiReplicatorRecipeMixin",
                    "art.arcane.auram.mixin.psychedelicraft.JeiFluidFocusMixin" ->
                    "mezz.jei.api.gui.builder.IRecipeLayoutBuilder";
            case "art.arcane.auram.mixin.botania.ManaPoolVaporMixin" ->
                    "vazkii.botania.common.block.block_entity.mana.ManaPoolBlockEntity";
            case "art.arcane.auram.mixin.botania.EndoflameEffectsMixin" ->
                    "vazkii.botania.common.block.flower.generating.EndoflameBlockEntity";
            case "art.arcane.auram.mixin.plantwind.OculusPlantMaterialMixin" -> "net.irisshaders.iris.shaderpack.materialmap.BlockMaterialMapping";
            case "art.arcane.auram.mixin.botania.ManaPoolRendererMixin" -> "net.irisshaders.iris.api.v0.IrisApi";
            case "art.arcane.auram.mixin.smartparticles.SelectionHeapMixin" -> "sp.mixin.ParticleManagerMixin";
            case "art.arcane.auram.mixin.fbp.BreakParticlesMixin",
                    "art.arcane.auram.mixin.fbp.MultipartParticlesMixin" -> "hantonik.fbp.mixin.MixinParticleEngine";
            case "art.arcane.auram.mixin.multipart.BlockMultipartTargetingMixin" -> "codechicken.multipart.block.BlockMultipart";
            case "art.arcane.auram.mixin.inventoryparticles.ClickParticlesMixin",
                    "art.arcane.auram.mixin.inventoryparticles.CreativeSlotWrapperAccess" ->
                    "net.lopymine.ip.mixin.ScreenHandlerMixin";
            case "art.arcane.auram.mixin.terrablender.BiomeFillMixin" -> "terrablender.worldgen.noise.Area";
            case "art.arcane.auram.mixin.bewitchment.SaltNeighborMixin" -> "moriyashiine.bewitchment.common.Bewitchment";
            case "art.arcane.auram.mixin.relics.FluidCollisionMixin" -> "it.hurts.sskirillss.relics.mixin.EntityMixin";
            case "art.arcane.auram.mixin.relics.ResearchKeyMixin" -> "net.createmod.ponder.enums.PonderKeybinds";
            case "art.arcane.auram.mixin.tectonic.FluidPickerMixin" ->
                    "dev.worldgen.tectonic.mixin.NoiseBasedChunkGeneratorMixin";
            case "art.arcane.auram.mixin.bettercaves.AquiferPositionMixin" ->
                    "com.yungnickyoung.minecraft.bettercaves.mixin.aquiferfix.AquiferMixin";
            case "art.arcane.auram.mixin.immersiveweathering.LeafPileSpeedMixin" ->
                    "com.ordana.immersive_weathering.blocks.LeafPileBlock";
            case "art.arcane.auram.mixin.psychedelicraft.MashTubFluidReadinessMixin" ->
                    "ivorius.psychedelicraft.mixin.EntityMashTubFluidMixin";
            case "art.arcane.auram.mixin.dimdoors.PlayerCollisionMixin" -> "org.dimdev.dimdoors.mixin.ServerPlayNetworkHandlerMixin";
            case "art.arcane.auram.mixin.distanthorizons.ChunkMapDemandMixin" ->
                    "com.seibel.distanthorizons.core.generation.WorldGenerationQueue";
            case "art.arcane.auram.mixin.voxy.LandingChunkDeliveryMixin" ->
                    "me.cortex.voxy.server.ServerLodService";
            case "art.arcane.auram.mixin.ftbessentials.RtpBiomeWaitMixin" -> "dev.ftb.mods.ftbessentials.command.TeleportCommands";
            case "art.arcane.auram.mixin.ftbessentials.OriginTeleportMixin" -> "dev.ftb.mods.ftbessentials.util.TeleportPos";
            case "art.arcane.auram.mixin.lithostitched.StructureStartTerrainMixin" ->
                    "dev.worldgen.lithostitched.worldgen.structure.AlternateJigsawGenerator";
            case "art.arcane.auram.mixin.veinst.VeinstToolMixin" ->
                    "net.mcreator.oreminer.procedures.IsSneakingProcedure";
            default -> null;
        };
    }

    @Override
    public void onLoad(String mixinPackage) {
        if (FMLLoader.getDist() == Dist.CLIENT) {
            // Keep Swinging Lanterns' mixin application audit; replace only its two terrain callbacks.
            MixinAnnotationAdjusterRegistrar.register((targets, mixin, method, annotation) ->
                    mixin.equals("dev.rilith.swinginglanterns.mixin.client.sodium.SodiumWorldSliceMixin")
                            && method.name.equals("swinginglanterns$hideChain")
                            && annotation.desc.equals("Lorg/spongepowered/asm/mixin/injection/Inject;") ? null : annotation);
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
        } else if (mixinClassName.equals("art.arcane.auram.mixin.horizon.DrawnGroundMixin")) {
            DrawnGroundTransform.apply(targetClass);
        } else if (mixinClassName.equals("art.arcane.auram.mixin.softimprints.SnapshotBoxFiniteMixin")) {
            SnapshotBoxFinite.apply(targetClass);
        }
    }
    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        if (mixinClassName.equals("art.arcane.auram.mixin.butchery.InventoryContainsMixin")) {
            InventoryContainsHooks.markStandardLookup(targetClass);
        } else if (mixinClassName.equals("art.arcane.auram.mixin.citadel.FluidLayerEventMixin")) {
            FluidLayerEventSkip.apply(targetClass);
        }
    }
}
