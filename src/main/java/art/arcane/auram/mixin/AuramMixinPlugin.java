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
        String anchor = switch (group) {
            case "adventuring" -> "net.mcreator.terramity.TerramityMod";
            case "apotheosis.progression" -> "dev.shadowsoffire.apotheosis.Apotheosis";
            case "butchery" -> "net.mcreator.butchery.ButcheryMod";
            case "chef" -> "vectorwing.farmersdelight.FarmersDelight";
            case "drugs" -> "ivorius.psychedelicraft.Psychedelicraft";
            case "fishing" -> "com.teammetallurgy.aquaculture.Aquaculture";
            case "imperium" -> targetClassName;
            case "mysticism" -> "com.blakebr0.mysticalagriculture.MysticalAgriculture";
            case "nomadic" -> "nomadictents.NomadicTents";
            case "trinkster" -> "com.mcjty.fancytrinkets.FancyTrinkets";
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
                    || group.equals("butchery")
                    || group.equals("chef")
                    || group.equals("drugs")
                    || group.equals("fishing")
                    || group.equals("mysticism")
                    || group.equals("nomadic")
                    || group.equals("trinkster")) {
                provider.getClassNode("art.arcane.adapt.api.AdaptApi");
            }
            if (!anchor.equals(targetClassName) && (group.equals("adventuring")
                    || group.equals("chef")
                    || group.equals("mysticism")
                    || group.equals("trinkster"))) {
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
