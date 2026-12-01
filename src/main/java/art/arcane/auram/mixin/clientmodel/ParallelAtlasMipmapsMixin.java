package art.arcane.auram.mixin.clientmodel;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

@Mixin(SpriteLoader.class)
abstract class ParallelAtlasMipmapsMixin {
    @Unique
    private static final boolean AURAM_PARALLEL_MIPMAPS =
            Boolean.parseBoolean(System.getProperty("auram.parallelAtlasMipmaps", "true"));

    @WrapOperation(method = "stitch", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/CompletableFuture;runAsync(Ljava/lang/Runnable;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Void> auram$splitMipmaps(Runnable serial, Executor executor,
                                                     Operation<CompletableFuture<Void>> original,
                                                     @Local Map<ResourceLocation, TextureAtlasSprite> sprites,
                                                     @Local(index = 10) int levels) {
        int workers = Math.min(Runtime.getRuntime().availableProcessors(), 4);
        if (!AURAM_PARALLEL_MIPMAPS || workers <= 1 || sprites.size() < 256) {
            return original.call(serial, executor);
        }
        var seen = Collections.newSetFromMap(new IdentityHashMap<SpriteContents, Boolean>());
        var independent = new ArrayList<SpriteContents>(sprites.size());
        var custom = new ArrayList<SpriteContents>();
        for (var sprite : sprites.values()) {
            var contents = sprite.contents();
            if (seen.add(contents)) {
                (contents.getClass() == SpriteContents.class ? independent : custom).add(contents);
            }
        }
        var next = new AtomicInteger();
        var tasks = new CompletableFuture<?>[workers];
        for (int worker = 0; worker < workers; worker++) {
            Runnable generate = () -> {
                for (int i = next.getAndIncrement(); i < independent.size(); i = next.getAndIncrement()) {
                    independent.get(i).increaseMipLevel(levels);
                }
            };
            tasks[worker] = original.call(generate, executor);
        }
        var prepared = CompletableFuture.allOf(tasks);
        // Third-party SpriteContents subclasses may use shared state.
        return custom.isEmpty() ? prepared : prepared.thenRunAsync(
                () -> custom.forEach(contents -> contents.increaseMipLevel(levels)), executor);
    }
}
