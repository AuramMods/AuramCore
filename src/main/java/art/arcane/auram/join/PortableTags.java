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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class PortableTags {
    private final Map<ResourceLocation, List<ResourceLocation>> members;
    private final List<ResourceLocation> names;
    private final Map<ResourceLocation, int[]> layout;

    private PortableTags(Map<ResourceLocation, List<ResourceLocation>> members) {
        this.members = Map.copyOf(members);
        var indices = new LinkedHashMap<ResourceLocation, Integer>();
        var tags = new HashMap<ResourceLocation, int[]>();
        members.forEach((tag, values) -> {
            int[] positions = new int[values.size()];
            for (int i = 0; i < positions.length; i++) {
                positions[i] = indices.computeIfAbsent(values.get(i), ignored -> indices.size());
            }
            tags.put(tag, positions);
        });
        this.names = List.copyOf(indices.keySet());
        this.layout = Map.copyOf(tags);
    }

    Map<ResourceLocation, List<ResourceLocation>> members() { return members; }

    static <T> PortableTags capture(Registry<T> registry, TagNetworkSerialization.NetworkPayload payload) {
        if (payload == null) return new PortableTags(Map.of());
        var members = new HashMap<ResourceLocation, List<ResourceLocation>>();
        wireMembers(payload).forEach((tag, ids) -> {
            List<ResourceLocation> values = new ArrayList<>(ids.size());
            ids.forEach((int id) -> values.add(registry.getKey(registry.byId(id))));
            members.put(tag, List.copyOf(values));
        });
        return new PortableTags(members);
    }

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
            var tags = buffer.readMap(FriendlyByteBuf::readResourceLocation, in -> List.copyOf(in.readList(FriendlyByteBuf::readResourceLocation)));
            if (buffer.isReadable()) throw new IllegalArgumentException("Invalid tag snapshot section");
            return new PortableTags(Map.copyOf(tags));
        } finally {
            buffer.release();
        }
    }

    boolean isAvailable(ResourceKey<? extends Registry<?>> key) {
        var registry = BuiltInRegistries.REGISTRY.get(key.location());
        return registry != null && names.stream().allMatch(registry::containsKey);
    }

    <T> TagNetworkSerialization.NetworkPayload bind(Registry<T> registry) {
        var resolved = new HashMap<ResourceLocation, IntList>();
        int[] numeric = new int[names.size()];
        for (int i = 0; i < numeric.length; i++) numeric[i] = registry.getId(registry.getOptional(names.get(i)).orElseThrow());
        layout.forEach((tag, positions) -> {
            var ids = new IntArrayList(positions.length);
            for (int position : positions) ids.add(numeric[position]);
            resolved.put(tag, ids);
        });
        return TagPayloadAccess.auram$create(resolved);
    }

    static Map<ResourceLocation, IntList> wireMembers(TagNetworkSerialization.NetworkPayload payload) {
        return ((TagPayloadAccess) (Object) payload).auram$tagIds();
    }
}
