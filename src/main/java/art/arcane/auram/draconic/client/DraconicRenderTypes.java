package art.arcane.auram.draconic.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.irisshaders.batchedentityrendering.impl.WrappableRenderType;
import net.irisshaders.batchedentityrendering.impl.wrappers.TaggingRenderTypeWrapper;
import net.irisshaders.iris.layer.InnerWrappedRenderType;
import net.irisshaders.iris.layer.OuterWrappedRenderType;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.IdentityHashMap;

@Mod.EventBusSubscriber(modid = "auram", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class DraconicRenderTypes {
    private static final int CAPACITY = 512;
    private static final IdentityHashMap<RenderType, Boolean> answers = new IdentityHashMap<>(CAPACITY);

    private DraconicRenderTypes() {}

    @SubscribeEvent
    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> clear());
    }

    public static void clear() {
        answers.clear();
    }

    public static boolean classify(RenderType type, Operation<Boolean> original) {
        Boolean answer = answers.get(type);
        if (answer != null) return answer;

        boolean result = original.call(type);
        if (hasStableMarkers(type)) {
            if (answers.size() == CAPACITY) answers.clear();
            answers.put(type, result);
        }
        return result;
    }

    private static boolean hasStableMarkers(RenderType type) {
        // These wrappers print a fixed prefix (or final integer tag) and their final parent's description.
        for (int depth = 0; depth < 8 && type != null; depth++) {
            Class<?> kind = type.getClass();
            if (kind == RenderType.CompositeRenderType.class && !(type instanceof WrappableRenderType)) {
                for (RenderStateShard shard : ((RenderType.CompositeRenderType) type).state.states) {
                    if (!hasStableMarkers(shard)) return false;
                }
                return true;
            }
            if (kind != InnerWrappedRenderType.class && kind != OuterWrappedRenderType.class
                    && kind != TaggingRenderTypeWrapper.class) return false;
            type = ((WrappableRenderType) type).unwrap();
        }
        return false;
    }

    private static boolean hasStableMarkers(RenderStateShard shard) {
        Class<?> kind = shard.getClass();
        if (kind.getDeclaringClass() != RenderStateShard.class) return false;
        // The vanilla shader shard prints its supplier. Only vanilla's own method references are known here.
        if (kind == RenderStateShard.ShaderStateShard.class) {
            var supplier = ((RenderStateShard.ShaderStateShard) shard).shader.orElse(null);
            return supplier == null || (supplier.getClass().isHidden()
                    && supplier.getClass().getNestHost() == RenderStateShard.class);
        }
        // Texture filter flags can change between true and false. Neither spelling contains a marker.
        if (kind == RenderStateShard.TextureStateShard.class) {
            var texture = ((RenderStateShard.TextureStateShard) shard).texture.orElse(null);
            return texture == null || texture.getClass() == ResourceLocation.class;
        }
        // Remaining vanilla shards print their final names, numbers and flags.
        return true;
    }
}
