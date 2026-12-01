package art.arcane.auram.mixin.join;

import art.arcane.auram.join.JoinSnapshotNetwork;
import art.arcane.auram.join.RecipeReloadNetwork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateTagsPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagNetworkSerialization;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

@Mixin(ClientPacketListener.class)
abstract class JoinClientListenerMixin {
    @Shadow @Final private Connection connection;
    @Shadow public abstract RegistryAccess registryAccess();

    @WrapOperation(method = "handleUpdateRecipes", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/network/protocol/game/ClientboundUpdateRecipesPacket;getRecipes()Ljava/util/List;"))
    private List<Recipe<?>> auram$bindPreparedRecipes(ClientboundUpdateRecipesPacket packet, Operation<List<Recipe<?>>> get) {
        return JoinSnapshotNetwork.restoreRecipes(connection, get.call(packet));
    }

    @Inject(method = "handleUpdateRecipes", at = @At("RETURN"))
    private void auram$finishRecipeReload(ClientboundUpdateRecipesPacket packet, CallbackInfo ci) {
        RecipeReloadNetwork.finish(connection);
    }

    @WrapOperation(method = "handleUpdateTags", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/network/protocol/game/ClientboundUpdateTagsPacket;getTags()Ljava/util/Map;"))
    private Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> auram$bindPreparedTags(
            ClientboundUpdateTagsPacket packet,
            Operation<Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload>> get) {
        return JoinSnapshotNetwork.restoreTags(connection, registryAccess(), get.call(packet));
    }
}
