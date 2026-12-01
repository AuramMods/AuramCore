package art.arcane.auram.mixin.clientmodel;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.function.BiConsumer;

@Pseudo
@Mixin(targets = {"com.ordana.immersive_weathering.dynamicpack.ClientDynamicResourcesHandler",
        "com.ordana.verdant.dynamicpack.ClientDynamicResourcesHandler"}, remap = false)
abstract class LeafPileAssetMixin {
    @ModifyArg(method = "regenerateDynamicAssets", index = 0, at = @At(value = "INVOKE", ordinal = 2,
            target = "Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V"))
    private BiConsumer<Object, Object> auram$skipUnsupportedLeaves(BiConsumer<Object, Object> generate,
                                                                  @Local(argsOnly = true) ResourceManager resources) {
        return (leaves, pile) -> {
            String missing = switch (leaves.toString()) {
                case "biomesoplenty:null" -> "biomesoplenty:textures/block/null_leaves.png";
                case "twilightforest:thorn" -> "twilightforest:textures/block/thorn_leaves.png";
                case "twilightforest:beanstalk" -> "twilightforest:textures/block/beanstalk_leaves.png";
                default -> null;
            };
            if (missing == null || resources.getResource(new ResourceLocation(missing)).isPresent()) {
                generate.accept(leaves, pile);
            }
        };
    }
}
