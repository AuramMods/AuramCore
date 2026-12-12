package art.arcane.auram.mixin.forge;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import io.netty.buffer.ByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.ServerStatusPing;
import net.minecraftforge.network.ServerStatusPing.ChannelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

@Mixin(value = ServerStatusPing.class, remap = false)
abstract class StatusPingChannelsMixin {
    @Inject(method = "toBuf", at = @At("HEAD"), require = 1)
    private void auram$groupChannels(CallbackInfoReturnable<ByteBuf> ci,
            @Share("byMod") LocalRef<Map<String, List<Entry<ResourceLocation, ChannelData>>>> byMod,
            @Share("nonMod") LocalRef<List<Entry<ResourceLocation, ChannelData>>> nonMod) {
        ServerStatusPing ping = (ServerStatusPing) (Object) this;
        var grouped = new HashMap<String, List<Entry<ResourceLocation, ChannelData>>>();
        var others = new ArrayList<Entry<ResourceLocation, ChannelData>>();
        for (var entry : ping.channels().entrySet()) {
            String namespace = entry.getKey().getNamespace();
            grouped.computeIfAbsent(namespace, key -> new ArrayList<>()).add(entry);
            if (!ping.mods().containsKey(namespace)) others.add(entry);
        }
        byMod.set(grouped);
        nonMod.set(others);
    }

    @Redirect(method = "toBuf", at = @At(value = "INVOKE", target =
            "Lnet/minecraftforge/network/ServerStatusPing;getChannelsForMod(Ljava/lang/String;)Ljava/util/List;"), require = 1)
    private List<Entry<ResourceLocation, ChannelData>> auram$modChannels(ServerStatusPing ping, String id,
            @Share("byMod") LocalRef<Map<String, List<Entry<ResourceLocation, ChannelData>>>> byMod) {
        return byMod.get().getOrDefault(id, List.of());
    }

    @Redirect(method = "toBuf", at = @At(value = "INVOKE", target =
            "Lnet/minecraftforge/network/ServerStatusPing;getNonModChannels()Ljava/util/List;"), require = 1)
    private List<Entry<ResourceLocation, ChannelData>> auram$otherChannels(ServerStatusPing ping,
            @Share("nonMod") LocalRef<List<Entry<ResourceLocation, ChannelData>>> nonMod) {
        return nonMod.get();
    }
}
