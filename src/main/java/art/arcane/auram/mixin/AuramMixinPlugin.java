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
        String group = mixinClassName.substring("art.arcane.auram.mixin.".length(), mixinClassName.lastIndexOf('.'));
        if (mixinClassName.endsWith(".FlightTimerOverlayMixin")) group = "overlay";
        String anchor = switch (group) {
            case "adventuring" -> "net.mcreator.terramity.TerramityMod";
            case "apotheosis.progression" -> "dev.shadowsoffire.apotheosis.Apotheosis";
            case "arcane" -> "com.stal111.forbidden_arcanus.ForbiddenArcanus";
            case "arcanearchives" -> "com.aranaira.arcanearchives.ArcaneArchives";
            case "arsmagicalegacy.progression" -> "com.github.minecraftschurlimods.arsmagicalegacy.api.ArsMagicaAPI";
            case "arsnouveau" -> "com.hollingsworth.arsnouveau.ArsNouveau";
            case "astral" -> "hellfirepvp.astralsorcery.common.research.ResearchManager";
            case "bewitchment.progression" -> "moriyashiine.bewitchment.common.Bewitchment";
            case "bloodmagic" -> "wayoftime.bloodmagic.common.item.BloodMagicItems";
            case "botania" -> "vazkii.botania.common.item.BotaniaItems";
            case "butchery" -> "net.mcreator.butchery.ButcheryMod";
            case "chef" -> "vectorwing.farmersdelight.FarmersDelight";
            case "drugs" -> "ivorius.psychedelicraft.Psychedelicraft";
            case "druid" -> "elucent.rootsclassic.Roots";
            case "embers" -> "com.rekindled.embers.RegistryManager";
            case "fishing" -> "com.teammetallurgy.aquaculture.Aquaculture";
            case "imperium" -> targetClassName;
            case "malum.progression" -> "com.sammy.malum.registry.common.item.ItemRegistry";
            case "mysticism" -> "com.blakebr0.mysticalagriculture.MysticalAgriculture";
            case "naturist" -> "de.ellpeck.naturesaura.NaturesAura";
            case "nomadic" -> "nomadictents.NomadicTents";
            case "occult" -> "com.klikli_dev.occultism.Occultism";
            case "thaumaturge" -> "com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess";
            case "theurgy" -> targetClassName;
            case "trinkster" -> "com.mcjty.fancytrinkets.FancyTrinkets";
            case "wicken" -> "net.joefoxe.hexerei.Hexerei";
            case "witchery" -> "art.arcane.witchery.Witchery";
            default -> switch (mixinClassName) {
                case "art.arcane.auram.mixin.arcane.FlightTimerOverlayMixin" -> "com.stal111.forbidden_arcanus.client.gui.overlay.FlightTimerOverlay";
                case "art.arcane.auram.mixin.chat.ChatHeadsMixin" -> "dzwdz.chat_heads.ChatHeads";
                case "art.arcane.auram.mixin.ftbessentials.OriginTeleportMixin" -> "dev.ftb.mods.ftbessentials.util.TeleportPos";
                case "art.arcane.auram.mixin.jade.AristocratToolHintMixin" -> "snownee.jade.impl.BlockAccessorClientHandler";
                case "art.arcane.auram.mixin.naturesaura.HudEquipmentMixin" -> "de.ellpeck.naturesaura.events.ClientEvents";
                case "art.arcane.auram.mixin.supplementaries.CartographerPreviewMixin", "art.arcane.auram.mixin.supplementaries.AdventurerMapPreviewMixin" -> "jeresources.collection.TradeList";
                default -> null;
            };
        };
        if (anchor == null) return true;
        try {
            var provider = MixinService.getService().getBytecodeProvider();
            if (group.equals("adventuring")
                    || group.equals("apotheosis.progression")
                    || group.equals("arcane")
                    || group.equals("arcanearchives")
                    || group.equals("arsmagicalegacy.progression")
                    || group.equals("arsnouveau")
                    || group.equals("astral")
                    || group.equals("bewitchment.progression")
                    || group.equals("bloodmagic")
                    || group.equals("botania")
                    || group.equals("butchery")
                    || group.equals("chef")
                    || group.equals("drugs")
                    || group.equals("druid")
                    || group.equals("embers")
                    || group.equals("fishing")
                    || group.equals("malum.progression")
                    || group.equals("mysticism")
                    || group.equals("naturist")
                    || group.equals("nomadic")
                    || group.equals("occult")
                    || group.equals("thaumaturge")
                    || group.equals("theurgy")
                    || group.equals("trinkster")
                    || group.equals("wicken")
                    || group.equals("witchery")) {
                provider.getClassNode("art.arcane.adapt.api.AdaptApi");
            }
            if (!anchor.equals(targetClassName) && (group.equals("adventuring")
                    || group.equals("arcane")
                    || group.equals("chef")
                    || group.equals("mysticism")
                    || group.equals("trinkster")
                    || group.equals("wicken"))) {
                provider.getClassNode(targetClassName);
            }
            provider.getClassNode(anchor);
            return true;
        } catch (ClassNotFoundException missing) {
            return false;
        } catch (IOException failure) {
            throw new IllegalStateException("Cannot read " + anchor, failure);
        }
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
