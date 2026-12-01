package art.arcane.auram.join;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.IdMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.List;
import java.util.Map;

/** Swap only the item IDs. Recipe, ingredient, count, and share-tag codecs remain vanilla. */
final class PortableRecipeBuffer extends FriendlyByteBuf {
    private final Map<ResourceLocation, Integer> writing;
    private final List<Item> reading;

    PortableRecipeBuffer(ByteBuf buffer, Map<ResourceLocation, Integer> writing, List<Item> reading) {
        super(buffer);
        this.writing = writing;
        this.reading = reading;
    }

    @Override
    public <T> void writeId(IdMap<T> registry, T value) {
        if (registry == BuiltInRegistries.ITEM && value instanceof Item item) {
            ResourceLocation name = BuiltInRegistries.ITEM.getKey(item);
            writeVarInt(writing.computeIfAbsent(name, ignored -> writing.size()));
        } else {
            super.writeId(registry, value);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T readById(IdMap<T> registry) {
        if (registry == BuiltInRegistries.ITEM) return (T) reading.get(readVarInt());
        return super.readById(registry);
    }
}
