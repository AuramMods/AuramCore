package art.arcane.auram.mixin.join;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagNetworkSerialization;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Map;

@Mixin(TagNetworkSerialization.NetworkPayload.class)
public interface TagPayloadAccess {
    @Invoker("<init>")
    static TagNetworkSerialization.NetworkPayload auram$create(Map<ResourceLocation, IntList> tags) {
        throw new AssertionError();
    }

    @Accessor("tags")
    Map<ResourceLocation, IntList> auram$tagIds();
}
