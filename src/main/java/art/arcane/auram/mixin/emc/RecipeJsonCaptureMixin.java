package art.arcane.auram.mixin.emc;

import art.arcane.auram.emc.capture.RecipeJsonStore;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

// Runs before KubeJS takes over recipe loading at the same point.
@Mixin(value = RecipeManager.class, priority = 100)
abstract class RecipeJsonCaptureMixin {
    @Inject(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("HEAD"))
    private void auram$captureRecipeJson(Map<ResourceLocation, JsonElement> recipes, ResourceManager resources,
                                         ProfilerFiller profiler, CallbackInfo ci) {
        RecipeJsonStore.recordDatapack(recipes);
    }
}
