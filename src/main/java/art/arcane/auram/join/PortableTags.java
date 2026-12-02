package art.arcane.auram.join;

import art.arcane.auram.mixin.join.TagPayloadAccess;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagNetworkSerialization;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

record PortableTags(Map<ResourceLocation, List<ResourceLocation>> members) {
    static <T> byte[] write(Registry<T> registry, TagNetworkSerialization.NetworkPayload payload) {
        if (payload == null) return new byte[] {0};
        return write(registry, wireMembers(payload));
    }

    static <T> byte[] write(Registry<T> registry, Map<ResourceLocation, IntList> members) {
        var tags = new TreeMap<>(members);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeMap(tags, FriendlyByteBuf::writeResourceLocation, (out, ids) -> {
                out.writeVarInt(ids.size());
                ids.forEach((int id) -> out.writeResourceLocation(registry.getKey(registry.byId(id))));
            });
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return bytes;
        } finally {
            buffer.release();
        }
    }

    static PortableTags read(byte[] bytes) {
        var buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes));
        try {
            var tags = buffer.readMap(FriendlyByteBuf::readResourceLocation, in -> in.readList(FriendlyByteBuf::readResourceLocation));
            if (buffer.isReadable()) throw new IllegalArgumentException("Invalid tag snapshot section");
            return new PortableTags(Map.copyOf(tags));
        } finally {
            buffer.release();
        }
    }

    boolean isAvailable(ResourceKey<? extends Registry<?>> key) {
        var registry = BuiltInRegistries.REGISTRY.get(key.location());
        return registry != null && members.values().stream().flatMap(List::stream).allMatch(registry::containsKey);
    }

    <T> TagNetworkSerialization.NetworkPayload bind(Registry<T> registry) {
        var resolved = new HashMap<ResourceLocation, IntList>();
        members.forEach((tag, names) -> {
            var ids = new IntArrayList(names.size());
            for (ResourceLocation name : names) {
                T value = registry.getOptional(name).orElseThrow();
                ids.add(registry.getId(value));
            }
            resolved.put(tag, ids);
        });
        return TagPayloadAccess.auram$create(resolved);
    }

    static Map<ResourceLocation, IntList> wireMembers(TagNetworkSerialization.NetworkPayload payload) {
        return ((TagPayloadAccess) (Object) payload).auram$tagIds();
    }
}
